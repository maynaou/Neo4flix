import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { IconComponent } from '../../shared/icon/icon.component';
import { PageMotionDirective, ScrollRevealDirective } from '../../shared/motion.directives';
import { AuthService } from '../../core/services/auth.service';
import { ProfileService } from '../../core/services/profile.service';
import { ToastService } from '../../core/services/toast.service';
import { Profile, UpdateProfileRequest } from '../../core/models/profile.model';

@Component({
  selector: 'nfx-profile-page',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    IconComponent,
    PageMotionDirective,
    ScrollRevealDirective,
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
    newPassword: ['', [Validators.required, Validators.minLength(8)]],
    confirmPassword: ['', Validators.required],
  });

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
          this.profile.set(profile);
          this.form.patchValue({ username: profile.username, email: profile.email });
          this.pending.set(false);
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
          this.notice.set('Votre mot de passe a été modifié.');
        },
        error: (error: unknown) => this.handleRequestError(error, 'password'),
      });
  }

  deleteAccount(): void {
    if (this.pending()) return;
    if (!window.confirm('La suppression de votre compte est définitive. Voulez-vous continuer ?'))
      return;

    this.pending.set(true);
    this.error.set('');
    this.profiles
      .deleteProfile()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.auth.clearSession();
          this.toast.show('Votre compte a été supprimé.');
          void this.router.navigate(['/']);
        },
        error: (error: unknown) => this.handleRequestError(error, 'delete'),
      });
  }

  hasError(field: 'username' | 'email'): boolean {
    const control = this.form.controls[field];
    return control.invalid && control.touched;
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

  private handleRequestError(error: unknown, operation: 'profile' | 'password' | 'delete'): void {
    this.pending.set(false);
    const message = this.requestErrorMessage(error);
    if (operation === 'password') this.passwordError.set(message);
    else this.error.set(message);
  }

  private requestErrorMessage(error: unknown): string {
    if (error instanceof HttpErrorResponse) {
      if (error.status === 400 && error.error?.code === 'INVALID_CURRENT_PASSWORD')
        return 'Le mot de passe actuel est incorrect.';
      if (error.status === 409)
        return 'Ce nom d’utilisateur ou cette adresse email est déjà utilisé.';
      if (error.status === 400) return 'Vérifiez les informations saisies.';
      if (error.status === 401) return 'Votre session a expiré. Connectez-vous à nouveau.';
    }
    return 'Une erreur est survenue. Réessayez dans un instant.';
  }
}
