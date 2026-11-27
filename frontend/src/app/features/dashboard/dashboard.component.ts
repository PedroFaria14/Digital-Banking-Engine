import { ChangeDetectionStrategy, Component, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { BankingApi } from '../../core/api/banking-api.service';
import { Account, Notification, Page, Transaction } from '../../core/api/models';
import { Session } from '../../core/auth/session.service';
import { ReadState } from '../../core/state/read-state';
import { AccountPickerComponent } from '../../shared/account-picker.component';
import { ApiAlertComponent } from '../../shared/api-alert.component';
import { IconComponent } from '../../shared/icon.component';
import { MoneyPipe } from '../../shared/money.pipe';
import { TransactionListComponent } from '../../shared/transaction-list.component';

@Component({
  selector: 'app-dashboard', imports: [RouterLink, DatePipe, AccountPickerComponent, ApiAlertComponent, IconComponent, MoneyPipe, TransactionListComponent],
  templateUrl: './dashboard.component.html', changeDetection: ChangeDetectionStrategy.OnPush,
})
export class DashboardComponent implements OnInit {
  private readonly api = inject(BankingApi);
  private readonly destroy = inject(DestroyRef);
  protected readonly session = inject(Session);
  protected readonly selected = signal('');
  protected readonly hidden = signal(false);
  protected readonly account = new ReadState<Account>(this.destroy);
  protected readonly recent = new ReadState<Page<Transaction>>(this.destroy);
  protected readonly notices = new ReadState<Page<Notification>>(this.destroy);

  ngOnInit(): void { this.notices.load(this.api.notifications(0, 3)); }
  protected firstName(): string { return this.session.profile()?.name.split(/\s+/)[0] ?? 'Cliente'; }
  protected select(id: string): void { this.selected.set(id); this.refresh(); }
  protected refresh(): void {
    if (!this.selected()) return;
    this.account.load(this.api.account(this.selected()));
    this.recent.load(this.api.statement(this.selected(), 0, 5));
  }
}
