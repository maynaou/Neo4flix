import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  ViewChild,
  computed,
  inject,
  signal,
} from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { IconComponent } from '../../shared/icon/icon.component';
import { PageMotionDirective, ScrollRevealDirective } from '../../shared/motion.directives';
import { PasswordStrengthComponent } from '../../shared/password-strength/password-strength.component';
import { AuthService } from '../../core/services/auth.service';
import { ProfileService } from '../../core/services/profile.service';
import { ToastService } from '../../core/services/toast.service';
import { Profile, TwoFactorSetup, UpdateProfileRequest } from '../../core/models/profile.model';
import {
  PASSWORD_ERROR,
  PASSWORD_MIN_LENGTH,
  PASSWORD_PATTERN,
} from '../../core/validation/password-policy';

type PasswordField = 'currentPassword' | 'newPassword' | 'confirmPassword';

interface FormError {
  fieldId: string;
  message: string;
}

@Component({
  selector: 'nfx-profile-page',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    IconComponent,
    PageMotionDirective,
    ScrollRevealDirective,
    PasswordStrengthComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './profile.page.html',
  styleUrl: './profile.page.css',
})
export class ProfilePage {
  private readonly profiles = inject(ProfileService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);
  private readonly destroyRef = inject(DestroyRef);

  readonly profile = signal<Profile | null>(null);
  readonly loading = signal(true);
  readonly pending = signal(false);
  readonly error = signal('');
  readonly notice = signal('');
  readonly passwordError = signal('');
  readonly profileErrors = signal<FormError[]>([]);
  readonly passwordErrors = signal<FormError[]>([]);
  readonly passwordMismatch = signal(false);
  readonly secretCopied = signal(false);
  readonly deleteError = signal('');
  readonly twoFactorSetup = signal<TwoFactorSetup | null>(null);
  readonly twoFactorConfirmDisable = signal(false);
  readonly twoFactorPending = signal(false);
  readonly twoFactorError = signal('');
  readonly isAdmin = computed(() => this.profile()?.role === 'ADMIN');
  readonly twoFactorEnabled = computed(() => this.profile()?.twoFactorEnabled === true);
  readonly initials = computed(() => {
    const username = this.profile()?.username?.trim();
    if (!username) return 'N';
    return username
      .split(/[\s_.-]+/)
      .filter(Boolean)
      .slice(0, 2)
      .map((part) => part[0])
      .join('')
      .toUpperCase();
  });
  private readonly passwordVisibility = signal<Record<PasswordField, boolean>>({
    currentPassword: false,
    newPassword: false,
    confirmPassword: false,
  });
  readonly form = inject(FormBuilder).nonNullable.group({
    username: [
      '',
      [
        Validators.required,
        Validators.minLength(3),
        Validators.maxLength(20),
        Validators.pattern(/^\w+$/),
      ],
    ],
    email: ['', [Validators.required, Validators.email]],
  });
  readonly passwordForm = inject(FormBuilder).nonNullable.group({
    currentPassword: ['', Validators.required],
    newPassword: [
      '',
      [
        Validators.required,
        Validators.minLength(PASSWORD_MIN_LENGTH),
        Validators.pattern(PASSWORD_PATTERN),
      ],
    ],
    confirmPassword: ['', Validators.required],
  });
  readonly newPasswordValue = toSignal(this.passwordForm.controls.newPassword.valueChanges, {
    initialValue: '',
  });
  readonly twoFactorForm = inject(FormBuilder).nonNullable.group({
    code: ['', [Validators.required, Validators.pattern(/^\d{6}$/)]],
  });
  @ViewChild('deleteDialog') private deleteDialog?: ElementRef<HTMLDialogElement>;
  @ViewChild('profileErrorSummary') private profileErrorSummary?: ElementRef<HTMLElement>;
  @ViewChild('passwordErrorSummary') private passwordErrorSummary?: ElementRef<HTMLElement>;

  constructor() {
    this.loadProfile();
  }

  saveProfile(): void {
    if (this.pending()) return;
    this.form.markAllAsTouched();
    this.error.set('');
    this.notice.set('');
    this.profileErrors.set(this.profileFormErrors());
    if (this.profileErrors().length) {
      this.focusSummary(this.profileErrorSummary);
      return;
    }

    this.pending.set(true);
    const values = this.form.getRawValue();
    this.profiles
      .updateProfile({ username: values.username.trim(), email: values.email.trim() })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (profile) => {
          const emailChanged =
            this.profile()?.email !== undefined && this.profile()?.email !== profile.email;
          this.profile.set(profile);
          this.form.patchValue({ username: profile.username, email: profile.email });
          this.pending.set(false);
          this.profileErrors.set([]);
          if (emailChanged) {
            this.profiles.clear();
            this.auth.clearSession();
            this.toast.success('Votre adresse email a été modifiée. Veuillez vous reconnecter.');
            void this.router.navigate(['/connexion']);
            return;
          }
          this.notice.set('Votre profil a été mis à jour.');
        },
        error: (error: unknown) => this.handleRequestError(error, 'profile'),
      });
  }

  changePassword(): void {
    if (this.pending()) return;
    this.passwordForm.markAllAsTouched();
    this.passwordError.set('');
    this.error.set('');
    this.notice.set('');
    const values = this.passwordForm.getRawValue();
    const mismatch = values.newPassword !== values.confirmPassword;
    this.passwordMismatch.set(mismatch);
    this.passwordErrors.set(this.passwordFormErrors(mismatch));
    if (this.passwordErrors().length) {
      this.focusSummary(this.passwordErrorSummary);
      return;
    }

    this.pending.set(true);
    const request: UpdateProfileRequest = {
      currentPassword: values.currentPassword,
      newPassword: values.newPassword,
    };
    this.profiles
      .updateProfile(request)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.passwordForm.reset();
          this.passwordErrors.set([]);
          this.passwordMismatch.set(false);
          this.pending.set(false);
          this.profiles.clear();
          this.auth.clearSession();
          this.toast.success('Votre mot de passe a été modifié. Veuillez vous reconnecter.');
          void this.router.navigate(['/connexion']);
        },
        error: (error: unknown) => this.handleRequestError(error, 'password'),
      });
  }

  startTwoFactorSetup(): void {
    if (this.twoFactorPending()) return;
    this.twoFactorError.set('');
    this.notice.set('');
    this.twoFactorConfirmDisable.set(false);
    this.twoFactorForm.reset();
    this.twoFactorPending.set(true);

    this.profiles
      .setupTwoFactor()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (setup) => {
          this.twoFactorSetup.set(setup);
          this.twoFactorPending.set(false);
        },
        error: (error: unknown) => {
          this.twoFactorPending.set(false);
          this.twoFactorError.set(this.twoFactorErrorMessage(error));
        },
      });
  }

  async copyTwoFactorSecret(): Promise<void> {
    const secret = this.twoFactorSetup()?.secret;
    if (!secret) return;

    try {
      await this.writeToClipboard(secret);
      this.secretCopied.set(true);
      setTimeout(() => this.secretCopied.set(false), 2500);
    } catch {
      // Clipboard access may be unavailable depending on browser permissions.
    }
  }

  cancelTwoFactorSetup(): void {
    if (this.twoFactorPending()) return;
    this.twoFactorSetup.set(null);
    this.secretCopied.set(false);
    this.twoFactorForm.reset();
    this.twoFactorError.set('');
  }

  confirmTwoFactorSetup(): void {
    if (this.twoFactorPending()) return;
    this.twoFactorForm.markAllAsTouched();
    this.twoFactorError.set('');
    this.notice.set('');
    if (this.twoFactorForm.invalid) return;

    const code = this.twoFactorForm.controls.code.value.trim();
    this.twoFactorPending.set(true);
    this.profiles
      .enableTwoFactor(code)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (status) => {
          this.applyTwoFactorStatus(status.enabled);
          this.twoFactorSetup.set(null);
          this.twoFactorForm.reset();
          this.twoFactorPending.set(false);
          this.notice.set('L’authentification à deux facteurs est activée.');
        },
        error: (error: unknown) => {
          this.twoFactorPending.set(false);
          this.twoFactorError.set(this.twoFactorErrorMessage(error));
        },
      });
  }

  requestDisableTwoFactor(): void {
    if (this.twoFactorPending()) return;
    this.twoFactorError.set('');
    this.notice.set('');
    this.twoFactorSetup.set(null);
    this.twoFactorForm.reset();
    this.twoFactorConfirmDisable.set(true);
  }

  cancelDisableTwoFactor(): void {
    if (this.twoFactorPending()) return;
    this.twoFactorConfirmDisable.set(false);
    this.twoFactorForm.reset();
    this.twoFactorError.set('');
  }

  confirmDisableTwoFactor(): void {
    if (this.twoFactorPending()) return;
    this.twoFactorForm.markAllAsTouched();
    this.twoFactorError.set('');
    this.notice.set('');
    if (this.twoFactorForm.invalid) return;

    const code = this.twoFactorForm.controls.code.value.trim();
    this.twoFactorPending.set(true);
    this.profiles
      .disableTwoFactor(code)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (status) => {
          this.applyTwoFactorStatus(status.enabled);
          this.twoFactorConfirmDisable.set(false);
          this.twoFactorForm.reset();
          this.twoFactorPending.set(false);
          this.notice.set('L’authentification à deux facteurs est désactivée.');
        },
        error: (error: unknown) => {
          this.twoFactorPending.set(false);
          this.twoFactorError.set(this.twoFactorErrorMessage(error));
        },
      });
  }

  openDeleteDialog(): void {
    if (this.pending()) return;

    this.deleteError.set('');
    this.deleteDialog?.nativeElement.showModal();
  }

  closeDeleteDialog(): void {
    if (this.pending()) return;
    this.deleteDialog?.nativeElement.close();
  }

  handleDeleteDialogCancel(event: Event): void {
    if (this.pending()) event.preventDefault();
  }

  confirmDeleteAccount(): void {
    if (this.pending()) return;

    this.deleteError.set('');
    this.pending.set(true);
    this.profiles
      .deleteProfile()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.pending.set(false);
          this.deleteDialog?.nativeElement.close();
          this.auth.clearSession();
          this.toast.success('Votre compte a été supprimé.');
          void this.router.navigate(['/']);
        },
        error: (error: unknown) => {
          this.pending.set(false);
          this.deleteError.set(this.requestErrorMessage(error));
        },
      });
  }

  resetDeleteDialog(): void {
    this.deleteError.set('');
  }

  hasError(field: 'username' | 'email'): boolean {
    const control = this.form.controls[field];
    return control.invalid && control.touched;
  }

  focusField(fieldId: string, event: Event): void {
    event.preventDefault();
    const field = document.getElementById(fieldId);
    if (field instanceof HTMLElement) {
      field.focus();
      field.scrollIntoView({ block: 'center', behavior: 'smooth' });
    }
  }

  clearPasswordFeedback(): void {
    if (this.passwordMismatch()) this.passwordMismatch.set(false);
    if (this.passwordErrors().length) this.passwordErrors.set([]);
    if (this.passwordError()) this.passwordError.set('');
  }

  clearProfileFeedback(): void {
    if (this.profileErrors().length) this.profileErrors.set([]);
  }

  isPasswordVisible(field: PasswordField): boolean {
    return this.passwordVisibility()[field];
  }

  togglePassword(field: PasswordField): void {
    this.passwordVisibility.update((visibility) => ({
      ...visibility,
      [field]: !visibility[field],
    }));
  }

  private profileFormErrors(): FormError[] {
    const errors: FormError[] = [];
    const username = this.form.controls.username;
    if (username.invalid) {
      errors.push({
        fieldId: 'profile-username',
        message: username.hasError('required')
          ? 'Le nom d’utilisateur est obligatoire.'
          : 'Le nom d’utilisateur doit contenir 3 à 20 lettres, chiffres ou underscores.',
      });
    }
    if (this.form.controls.email.invalid) {
      errors.push({ fieldId: 'profile-email', message: 'Indiquez une adresse email valide.' });
    }
    return errors;
  }

  private passwordFormErrors(mismatch: boolean): FormError[] {
    const errors: FormError[] = [];
    const controls = this.passwordForm.controls;
    if (controls.currentPassword.invalid) {
      errors.push({
        fieldId: 'current-password',
        message: 'Indiquez votre mot de passe actuel.',
      });
    }
    if (controls.newPassword.invalid) {
      errors.push({
        fieldId: 'new-password',
        message: 'Le nouveau mot de passe ne respecte pas encore tous les critères.',
      });
    }
    if (controls.confirmPassword.invalid) {
      errors.push({
        fieldId: 'confirm-password',
        message: 'Confirmez votre nouveau mot de passe.',
      });
    } else if (mismatch) {
      errors.push({
        fieldId: 'confirm-password',
        message: 'Les nouveaux mots de passe ne correspondent pas.',
      });
    }
    return errors;
  }

  private focusSummary(summary?: ElementRef<HTMLElement>): void {
    const element = summary?.nativeElement;
    if (!element) return;
    setTimeout(() => element.focus());
  }

  private loadProfile(): void {
    this.profiles
      .getProfile()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (profile) => {
          this.profile.set(profile);
          this.form.patchValue({ username: profile.username, email: profile.email });
          this.loading.set(false);
        },
        error: (error: unknown) => {
          this.loading.set(false);
          this.error.set(this.requestErrorMessage(error));
        },
      });
  }

  private handleRequestError(error: unknown, operation: 'profile' | 'password'): void {
    this.pending.set(false);
    const message = this.requestErrorMessage(error);
    if (operation === 'password') this.passwordError.set(message);
    else this.error.set(message);
  }
  private async writeToClipboard(text: string): Promise<void> {
    if (navigator.clipboard?.writeText) {
      await navigator.clipboard.writeText(text);
      return;
    }

    const textarea = document.createElement('textarea');
    textarea.value = text;
    textarea.setAttribute('readonly', '');
    textarea.style.position = 'fixed';
    textarea.style.opacity = '0';
    document.body.appendChild(textarea);
    textarea.select();
    try {
      if (!document.execCommand('copy')) throw new Error('Copy command failed');
    } finally {
      textarea.remove();
    }
  }

  private applyTwoFactorStatus(enabled: boolean): void {
    this.profile.update((profile) =>
      profile ? { ...profile, twoFactorEnabled: enabled } : profile,
    );
  }

  private twoFactorErrorMessage(error: unknown): string {
    if (error instanceof HttpErrorResponse) {
      const code = error.error?.code;
      if (code === 'INVALID_TWO_FACTOR_CODE') return 'Code de vérification invalide.';
      if (code === 'TWO_FACTOR_SETUP_REQUIRED')
        return 'La configuration a expiré. Relancez l’activation de la 2FA.';
      if (code === 'TWO_FACTOR_ALREADY_ENABLED')
        return 'L’authentification à deux facteurs est déjà activée.';
      if (error.status === 401) return 'Votre session a expiré. Connectez-vous à nouveau.';
    }
    return 'Une erreur est survenue. Réessayez dans un instant.';
  }

  private requestErrorMessage(error: unknown): string {
    if (error instanceof HttpErrorResponse) {
      if (error.status === 400 && error.error?.code === 'INVALID_CURRENT_PASSWORD')
        return 'Le mot de passe actuel est incorrect.';
      if (error.status === 400 && error.error?.code === 'WEAK_PASSWORD')
        return String(error.error.message ?? PASSWORD_ERROR);
      if (error.status === 409)
        return 'Ce nom d’utilisateur ou cette adresse email est déjà utilisé.';
      if (error.status === 400) return 'Vérifiez les informations saisies.';
      if (error.status === 401) return 'Votre session a expiré. Connectez-vous à nouveau.';
    }
    return 'Une erreur est survenue. Réessayez dans un instant.';
  }
}
