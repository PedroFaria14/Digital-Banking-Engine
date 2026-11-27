import { Pipe, PipeTransform } from '@angular/core';
import { formatMoney } from '../core/money/money';

@Pipe({ name: 'money' })
export class MoneyPipe implements PipeTransform {
  transform(value: string | null | undefined): string { return value == null ? '—' : formatMoney(value); }
}
