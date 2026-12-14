import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { IconComponent } from '../icon/icon.component';

interface PasswordCheck {
  label: string;
  ok: boolean;
}

interface PasswordStrength {
  label: string;
  level: 0 | 1 | 2 | 3;
}

@Component({
  selector: 'nfx-password-strength',
  imports: [IconComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './password-strength.component.html',
  styleUrl: './password-strength.component.css',
})
export class PasswordStrengthComponent {
  readonly password = input<string>('');

  readonly checks = computed<PasswordCheck[]>(() => {
    const value = this.password();
    return [
      { label: '12 caractères minimum', ok: value.length >= 12 },
      { label: 'Une minuscule', ok: /[a-z]/.test(value) },
      { label: 'Une majuscule', ok: /[A-Z]/.test(value) },
      { label: 'Un chiffre', ok: /\d/.test(value) },
      { label: 'Un caractère spécial', ok: /[^A-Za-z0-9]/.test(value) },
    ];
  });

  readonly score = computed(() => this.checks().filter((check) => check.ok).length);
  readonly complete = computed(() => this.score() === this.checks().length);
  readonly strength = computed<PasswordStrength>(() => {
    if (!this.password()) return { label: '', level: 0 };
    if (this.complete()) return { label: 'Fort', level: 3 };
    if (this.score() >= 3) return { label: 'Moyen', level: 2 };
    return { label: 'Faible', level: 1 };
  });
  readonly meterPercent = computed(() => (this.score() / this.checks().length) * 100);
}
