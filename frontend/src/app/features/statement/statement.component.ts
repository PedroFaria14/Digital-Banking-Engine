import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { distinctUntilChanged, map } from 'rxjs';
import { BankingApi } from '../../core/api/banking-api.service';
import { Account, Page, StatementFilters, Transaction, TransactionType } from '../../core/api/models';
import { dateFilters } from '../../core/dates/date-filters';
import { isId } from '../../core/money/money';
import { ReadState } from '../../core/state/read-state';
import { AccountPickerComponent } from '../../shared/account-picker.component';
import { ApiAlertComponent } from '../../shared/api-alert.component';
import { MoneyPipe } from '../../shared/money.pipe';
import { PaginationComponent } from '../../shared/pagination.component';
import { TransactionListComponent } from '../../shared/transaction-list.component';

@Component({
  selector: 'app-statement', imports: [ReactiveFormsModule, AccountPickerComponent, ApiAlertComponent, MoneyPipe, PaginationComponent, TransactionListComponent],
  templateUrl: './statement.component.html', changeDetection: ChangeDetectionStrategy.OnPush,
})
export class StatementComponent {
  private readonly api = inject(BankingApi);
  private readonly destroy = inject(DestroyRef);
  private readonly route = inject(ActivatedRoute);
  protected readonly selected = signal('');
  protected readonly rows = new ReadState<Page<Transaction>>(this.destroy);
  protected readonly account = new ReadState<Account>(this.destroy);
  protected readonly filterError = signal('');
  protected readonly form = inject(FormBuilder).nonNullable.group({ from: [''], through: [''], type: ['' as '' | TransactionType] });
  private applied: StatementFilters = {};
  private page = 0;

  constructor() {
    this.route.queryParamMap.pipe(map(params => params.get('conta') ?? ''), distinctUntilChanged(),
      takeUntilDestroyed(this.destroy)).subscribe(id => { if (isId(id)) this.select(id); });
  }
  protected select(id: string): void { this.selected.set(id); this.account.load(this.api.account(id)); this.load(0); }
  protected load(page = this.page): void {
    if (!this.selected()) return;
    this.page = page;
    this.rows.load(this.api.statement(this.selected(), page, 10, this.applied));
  }
  protected apply(): void {
    const { from, through, type } = this.form.getRawValue();
    try { this.applied = dateFilters(from, through, type); this.filterError.set(''); this.load(0); }
    catch (error) { this.filterError.set(error instanceof Error ? error.message : 'Confira o período.'); }
  }
  protected clear(): void { this.form.reset(); this.applied = {}; this.filterError.set(''); this.load(0); }
}
