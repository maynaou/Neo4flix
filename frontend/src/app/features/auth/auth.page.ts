import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  effect,
  inject,
  input,
  signal,
} from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { ReactiveFormsModule, FormBuilder, Validators } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { Observable } from 'rxjs';
import { AuthService } from '../../core/services/auth.service';
import { ToastService } from '../../core/services/toast.service';
import {
  PASSWORD_ERROR,
  PASSWORD_MIN_LENGTH,
  PASSWORD_PATTERN,
} from '../../core/validation/password-policy';
import { IconComponent } from '../../shared/icon/icon.component';
import { PageMotionDirective, ScrollRevealDirective } from '../../shared/motion.directives';
import { PasswordStrengthComponent } from '../../shared/password-strength/password-strength.component';

type Field = 'identifier' | 'username' | 'email' | 'password';

@Component({
  selector: 'nfx-auth-page',
  imports: [
    RouterLink,
    ReactiveFormsModule,
    IconComponent,
    PageMotionDirective,
    ScrollRevealDirective,
    PasswordStrengthComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './auth.page.html',
  styleUrl: './auth.page.css',
})
export class AuthPage {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);
  private readonly destroyRef = inject(DestroyRef);
  readonly mode = input.required<'login' | 'register'>();
  readonly inscrit = input<string | string[]>();
  readonly isRegister = computed(() => this.mode() === 'register');
  readonly registered = computed(() => {
    const inscrit = this.inscrit();
    return (Array.isArray(inscrit) ? inscrit[0] : inscrit) === '1';
  });
  readonly form = inject(FormBuilder).nonNullable.group({
    identifier: [''],
    username: [''],
    email: [''],
    password: [''],
    twoFactorCode: [''],
  });
  readonly passwordValue = toSignal(this.form.controls.password.valueChanges, { initialValue: '' });
  readonly submitted = signal(false);
  readonly pending = signal(false);
  readonly showPassword = signal(false);
  readonly twoFactorRequired = signal(false);
  readonly toggle = (value: boolean) => !value;

  constructor() {
    effect(() => {
      const register = this.isRegister();
      this.form.reset();
      this.submitted.set(false);
      this.showPassword.set(false);
      this.twoFactorRequired.set(false);
      this.form.controls.identifier.setValidators(register ? [] : [Validators.required]);
      this.form.controls.username.setValidators(
        register
          ? [
              Validators.required,
              Validators.minLength(3),
              Validators.maxLength(20),
              Validators.pattern(/^\w+$/),
            ]
          : [],
      );
      this.form.controls.email.setValidators(
        register ? [Validators.required, Validators.email] : [],
      );
      this.form.controls.password.setValidators(
        register
          ? [
              Validators.required,
              Validators.minLength(PASSWORD_MIN_LENGTH),
              Validators.pattern(PASSWORD_PATTERN),
            ]
          : [Validators.required],
      );
      this.form.controls.twoFactorCode.setValidators([]);
      Object.values(this.form.controls).forEach((control) => control.updateValueAndValidity());
    });

    effect(() => {
      if (this.registered() && !this.isRegister()) {
        this.toast.success(
          'Votre compte est créé. Vous pouvez maintenant vous connecter.',
          'Bienvenue !',
        );
      }
    });
  }

  fields(): Field[] {
    return this.isRegister() ? ['username', 'email', 'password'] : ['identifier', 'password'];
  }
  invalidFields(): Field[] {
    return this.fields().filter((field) => this.hasError(field));
  }
  hasError(field: Field): boolean {
    const control = this.form.controls[field];
    return control.invalid && (control.touched || this.submitted());
  }
  fieldError(field: Field): string {
    const errors = this.form.controls[field].errors;
    if (!errors) return '';
    if (errors['server']) return String(errors['server']);
    if (errors['required'])
      return {
        username: 'Choisissez un nom d’utilisateur.',
        email: 'Indiquez votre adresse email.',
        identifier: 'Indiquez votre email ou nom d’utilisateur.',
        password: 'Indiquez votre mot de passe.',
      }[field];
    if (field === 'email') return 'Indiquez une adresse email valide.';
    if (field === 'password') return 'Le mot de passe ne respecte pas encore tous les critères.';
    return 'Le nom doit contenir 3 à 20 lettres, chiffres ou underscores.';
  }

  submit(): void {
    if (this.pending()) return;
    this.submitted.set(true);
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      this.toast.error(
        this.validationMessage(),
        this.isRegister() ? 'Inscription incomplète' : 'Connexion incomplète',
      );
      return;
    }
    this.pending.set(true);
    const register = this.isRegister();
    this.createAuthenticationRequest(register)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => this.handleAuthenticationSuccess(register),
        error: (error: unknown) => this.handleAuthenticationFailure(error),
      });
  }

  private createAuthenticationRequest(register: boolean): Observable<void> {
    const values = this.form.getRawValue();
    if (!register)
      return this.auth.login(
        values.identifier.trim(),
        values.password,
        values.twoFactorCode.trim() || undefined,
      );
    return this.auth.register({
      username: values.username.trim(),
      email: values.email.trim(),
      password: values.password,
    });
  }

  private handleAuthenticationSuccess(register: boolean): void {
    this.pending.set(false);
    if (register) {
      void this.router.navigate(['/connexion'], { queryParams: { inscrit: 1 } });
      return;
    }
    this.toast.success('Bienvenue dans votre univers Neo4flix.');
    void this.router.navigate(['/']);
  }

  private handleAuthenticationFailure(error: unknown): void {
    this.pending.set(false);
    if (!this.isRegister() && error instanceof HttpErrorResponse && error.status === 401) {
      const code = error.error?.code;
      if (code === 'TWO_FACTOR_REQUIRED') {
        this.requireTwoFactor();
        return;
      }
      if (code === 'INVALID_TWO_FACTOR_CODE') {
        this.requireTwoFactor();
        this.form.controls.twoFactorCode.setErrors({ server: 'Code de vérification invalide.' });
        this.toast.error(
          'Le code de vérification est invalide ou expiré.',
          'Connexion impossible',
        );
        return;
      }
    }
    if (error instanceof HttpErrorResponse && error.status === 400) {
      this.applyServerFieldErrors(error.error);
    }
    const fieldErrors = this.invalidFields()
      .map((field) => this.fieldError(field))
      .filter(Boolean);
    const baseMessage = this.requestErrorMessage(error);
    const message = fieldErrors.length ? `${baseMessage} ${fieldErrors.join(' ')}` : baseMessage;
    this.toast.error(
      message,
      this.isRegister() ? 'Création du compte impossible' : 'Connexion impossible',
    );
  }

  private requireTwoFactor(): void {
    this.twoFactorRequired.set(true);
    this.form.controls.twoFactorCode.setValidators([
      Validators.required,
      Validators.pattern(/^\d{6}$/),
    ]);
    this.form.controls.twoFactorCode.updateValueAndValidity();
  }

  private requestErrorMessage(error: unknown): string {
    if (error instanceof HttpErrorResponse) {
      if (error.error?.code === 'WEAK_PASSWORD')
        return String(error.error.message ?? PASSWORD_ERROR);
      switch (error.status) {
        case 401:
          return 'Email, nom d’utilisateur ou mot de passe incorrect. Vérifiez vos informations.';
        case 409:
          return 'Ce nom d’utilisateur ou cette adresse email est déjà utilisé.';
        case 400:
          return 'Vérifiez les informations de votre formulaire.';
      }
    }
    return 'La connexion est momentanément indisponible. Réessayez dans un instant.';
  }

  private applyServerFieldErrors(response: unknown): void {
    if (!response || typeof response !== 'object') return;
    const errors = response as Record<string, unknown>;
    for (const field of this.fields()) {
      if (typeof errors[field] !== 'string') continue;
      this.form.controls[field].setErrors({ server: this.fieldErrorForServer(field) });
    }
  }

  private validationMessage(): string {
    const messages = this.invalidFields()
      .map((field) => this.fieldError(field))
      .filter(Boolean);
    return messages.length
      ? messages.join(' ')
      : 'Quelques champs sont à corriger avant de continuer.';
  }

  private fieldErrorForServer(field: Field): string {
    return field === 'email'
      ? 'Vérifiez votre adresse email.'
      : field === 'password'
        ? PASSWORD_ERROR
        : 'Vérifiez le nom d’utilisateur : 3 à 20 lettres, chiffres ou underscores.';
  }
}
