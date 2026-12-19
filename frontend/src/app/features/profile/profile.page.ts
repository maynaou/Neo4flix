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
import { Profile, UpdateProfileRequest } from '../../core/models/profile.model';
import {
  PASSWORD_ERROR,
  PASSWORD_MIN_LENGTH,
  PASSWORD_PATTERN,
} from '../../core/validation/password-policy';

type PasswordField = 'currentPassword' | 'newPassword' | 'confirmPassword';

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
  readonly deleteError = signal('');
  readonly isAdmin = computed(() => this.profile()?.role === 'ADMIN');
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
  @ViewChild('deleteDialog') private deleteDialog?: ElementRef<HTMLDialogElement>;

  constructor() {
    this.loadProfile();
  }

  saveProfile(): void {
    if (this.pending()) return;
    this.form.markAllAsTouched();
    this.error.set('');
    this.notice.set('');
    if (this.form.invalid) return;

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
    if (this.passwordForm.invalid) return;

    const values = this.passwordForm.getRawValue();
    if (values.newPassword !== values.confirmPassword) {
      this.passwordError.set('Les nouveaux mots de passe ne correspondent pas.');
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
          this.pending.set(false);
          this.profiles.clear();
          this.auth.clearSession();
          this.toast.success('Votre mot de passe a été modifié. Veuillez vous reconnecter.');
          void this.router.navigate(['/connexion']);
        },
        error: (error: unknown) => this.handleRequestError(error, 'password'),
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

  isPasswordVisible(field: PasswordField): boolean {
    return this.passwordVisibility()[field];
  }

  togglePassword(field: PasswordField): void {
    this.passwordVisibility.update((visibility) => ({
      ...visibility,
      [field]: !visibility[field],
    }));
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
