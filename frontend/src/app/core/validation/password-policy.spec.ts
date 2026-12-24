import { describe, expect, it } from 'vitest';
import { PASSWORD_PATTERN } from './password-policy';

describe('PASSWORD_PATTERN', () => {
  it('accepts a password containing every required character type', () => {
    expect(PASSWORD_PATTERN.test('StrongPassword1!')).toBe(true);
  });

  it('rejects passwords shorter than 12 characters', () => {
    expect(PASSWORD_PATTERN.test('Ab1!')).toBe(false);
  });

  it('rejects passwords missing uppercase, lowercase, digit or symbol', () => {
    expect(PASSWORD_PATTERN.test('strongpassword1')).toBe(false);
    expect(PASSWORD_PATTERN.test('STRONGPASSWORD1!')).toBe(false);
    expect(PASSWORD_PATTERN.test('StrongPassword!!')).toBe(false);
    expect(PASSWORD_PATTERN.test('StrongPassword1')).toBe(false);
  });
});
