import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, DestroyRef, inject, OnInit } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { distinctUntilChanged, map } from 'rxjs';
import { BankingApi } from '../../core/api/banking-api.service';
import { Account, Page, Transaction } from '../../core/api/models';
import { Session } from '../../core/auth/session.service';
import { ReadState } from '../../core/state/read-state';
import { ApiAlertComponent } from '../../shared/api-alert.component';
import { IconComponent } from '../../shared/icon.component';
import { MoneyPipe } from '../../shared/money.pipe';
import { TransactionListComponent } from '../../shared/transaction-list.component';

@Component({
  selector: 'app-account-detail', imports: [RouterLink, DatePipe, ApiAlertComponent, IconComponent, MoneyPipe, TransactionListComponent],
  templateUrl: './account-detail.component.html', changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AccountDetailComponent implements OnInit {
  private readonly api = inject(BankingApi);
  private readonly destroy = inject(DestroyRef);
  protected readonly session = inject(Session);
  private readonly route = inject(ActivatedRoute);
  private id = '';
  protected readonly account = new ReadState<Account>(this.destroy);
  protected readonly recent = new ReadState<Page<Transaction>>(this.destroy);
  ngOnInit(): void {
    this.route.paramMap.pipe(map(params => params.get('id') ?? ''), distinctUntilChanged(),
      takeUntilDestroyed(this.destroy)).subscribe(id => { this.id = id; this.load(); });
  }
  protected load(): void { this.account.load(this.api.account(this.id)); this.recent.load(this.api.statement(this.id, 0, 5)); }
}
