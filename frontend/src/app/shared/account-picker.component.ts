import { ChangeDetectionStrategy, Component, DestroyRef, inject, input, OnInit, output, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { BankingApi } from '../core/api/banking-api.service';
import { Account, Id, Pagination } from '../core/api/models';
import { ApiFailure } from '../core/api/api-failure';
import { formatCount } from '../core/money/money';
import { ApiAlertComponent } from './api-alert.component';

@Component({
  selector: 'app-account-picker', imports: [RouterLink, ApiAlertComponent],
  templateUrl: './account-picker.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AccountPickerComponent implements OnInit {
  readonly selectedId = input<Id>('');
  readonly label = input('Sua conta');
  readonly picked = output<Id>();
  protected readonly accounts = signal<Account[]>([]);
  protected readonly pagination = signal<Pagination | null>(null);
  protected readonly loading = signal(false);
  protected readonly error = signal<ApiFailure | null>(null);
  protected nextPage = 0;
  protected lastAttempt = 0;
  protected readonly count = formatCount;
  private readonly api = inject(BankingApi);
  private readonly destroyRef = inject(DestroyRef);

  ngOnInit(): void { this.load(0); }
  protected containsSelected(): boolean { return this.accounts().some(account => account.id === this.selectedId()); }
  protected hasMore(): boolean { const page = this.pagination(); return !!page && page.page < 10000 && BigInt(page.page + 1) < BigInt(page.totalPages); }
  protected load(page: number): void {
    if (this.loading()) return;
    this.lastAttempt = page;
    this.loading.set(true);
    this.error.set(null);
    this.api.accounts(page, 100).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: result => {
        const merged = new Map((page === 0 ? [] : this.accounts()).map(account => [account.id, account]));
        result.data.forEach(account => merged.set(account.id, account));
        this.accounts.set([...merged.values()]);
        this.pagination.set(result.pagination);
        this.nextPage = page + 1;
        this.loading.set(false);
        if (!this.selectedId() && result.data.length) {
          queueMicrotask(() => { if (!this.destroyRef.destroyed && !this.selectedId()) this.picked.emit(result.data[0].id); });
        }
      },
      error: (failure: ApiFailure) => { this.error.set(failure); this.loading.set(false); },
    });
  }
}
