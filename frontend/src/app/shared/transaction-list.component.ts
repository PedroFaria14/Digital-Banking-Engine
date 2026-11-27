import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { Transaction, TransactionType } from '../core/api/models';
import { MoneyPipe } from './money.pipe';
import { IconComponent } from './icon.component';

export const transactionLabels: Record<TransactionType, string> = { DEPOSIT: 'Depósito', WITHDRAWAL: 'Saque', TRANSFER: 'Transferência' };

@Component({
  selector: 'app-transaction-list', imports: [DatePipe, MoneyPipe, IconComponent],
  templateUrl: './transaction-list.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class TransactionListComponent {
  readonly items = input<Transaction[]>([]);
  readonly accountId = input('');
  readonly emptyText = input('Suas operações confirmadas aparecerão aqui.');
  protected readonly labels = transactionLabels;
  protected incoming(transaction: Transaction): boolean { return transaction.destinationAccountId === this.accountId(); }
  protected related(transaction: Transaction): string {
    if (transaction.type === 'DEPOSIT') return 'Entrada simulada';
    if (transaction.type === 'WITHDRAWAL') return 'Saída simulada';
    return this.incoming(transaction) ? `Da conta ID ${transaction.sourceAccountId}` : `Para a conta ID ${transaction.destinationAccountId}`;
  }
}
