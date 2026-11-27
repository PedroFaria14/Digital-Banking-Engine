import { ChangeDetectionStrategy, Component, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { BankingApi } from '../../core/api/banking-api.service';
import { ApiFailure } from '../../core/api/api-failure';
import { Account, Page } from '../../core/api/models';
import { ReadState } from '../../core/state/read-state';
import { ApiAlertComponent } from '../../shared/api-alert.component';
import { IconComponent } from '../../shared/icon.component';
import { MoneyPipe } from '../../shared/money.pipe';
import { PaginationComponent } from '../../shared/pagination.component';

@Component({
  selector: 'app-accounts', imports: [RouterLink, ApiAlertComponent, IconComponent, MoneyPipe, PaginationComponent],
  templateUrl: './accounts.component.html', changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AccountsComponent implements OnInit {
  private readonly api = inject(BankingApi);
  private readonly destroy = inject(DestroyRef);
  protected readonly list = new ReadState<Page<Account>>(this.destroy);
  protected readonly confirming = signal(false);
  protected readonly creating = signal(false);
  protected readonly createError = signal<ApiFailure | null>(null);
  protected readonly notice = signal('');
  protected readonly copied = signal('');
  private page = 0;

  ngOnInit(): void { this.load(0); }
  protected load(page = this.page): void { this.page = page; this.list.load(this.api.accounts(page, 6)); }
  protected create(): void {
    if (this.creating()) return;
    this.creating.set(true); this.createError.set(null); this.notice.set('');
    this.api.createAccount().pipe(takeUntilDestroyed(this.destroy)).subscribe({
      next: account => { this.creating.set(false); this.confirming.set(false); this.notice.set(`Conta ${account.number} criada com saldo zero.`); this.load(0); },
      error: (failure: ApiFailure) => { this.creating.set(false); this.createError.set(failure); },
    });
  }
  protected async copy(id: string): Promise<void> {
    try { await navigator.clipboard.writeText(id); this.copied.set(id); }
    catch { this.notice.set(`Não foi possível copiar automaticamente. Seu ID é ${id}.`); }
  }
}
