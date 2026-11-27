import { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';
import { isId, normaliseMoney } from '../core/money/money';

export const passwordValidator: ValidatorFn = (control: AbstractControl): ValidationErrors | null => {
  const value: unknown = control.value;
  return typeof value === 'string' && value.trim() && Array.from(value).length >= 12 && new TextEncoder().encode(value).length <= 72
    ? null : { passwordPolicy: true };
};
export const moneyValidator: ValidatorFn = control => typeof control.value === 'string' && normaliseMoney(control.value, true) !== null
  ? null : { money: true };
export const idValidator: ValidatorFn = control => typeof control.value === 'string' && isId(control.value) ? null : { accountId: true };
export const confirmationValidator: ValidatorFn = control => control.get('password')?.value === control.get('confirmation')?.value
  ? null : { confirmation: true };
