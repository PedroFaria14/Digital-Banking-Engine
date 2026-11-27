import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { BankingApi } from '../../core/api/banking-api.service';
import { ApiFailure } from '../../core/api/api-failure';
import { Notification, Page } from '../../core/api/models';
import { ReadState } from '../../core/state/read-state';
import { ApiAlertComponent } from '../../shared/api-alert.component';
import { IconComponent } from '../../shared/icon.component';
import { PaginationComponent } from '../../shared/pagination.component';

@Component({
  selector: 'app-notifications', imports: [DatePipe, ApiAlertComponent, IconComponent, PaginationComponent],
  templateUrl: './notifications.component.html', changeDetection: ChangeDetectionStrategy.OnPush,
})
export class NotificationsComponent implements OnInit {
  private readonly api = inject(BankingApi);
  private readonly destroy = inject(DestroyRef);
  protected readonly list = new ReadState<Page<Notification>>(this.destroy);
  protected readonly marking = signal<Set<string>>(new Set());
  protected readonly error = signal<ApiFailure | null>(null);
  private page = 0;
  ngOnInit(): void { this.load(0); }
  protected load(page = this.page): void { this.page = page; this.error.set(null); this.list.load(this.api.notifications(page, 10)); }
  protected unreadOnPage(): number { return this.list.value()?.data.filter(item => item.readAt === null).length ?? 0; }
  protected mark(id: string): void {
    if (this.marking().has(id)) return;
    this.marking.update(current => new Set([...current, id])); this.error.set(null);
    this.api.markRead(id).pipe(takeUntilDestroyed(this.destroy)).subscribe({
      next: changed => { this.list.value.update(page => page ? { ...page, data: page.data.map(item => item.id === id ? changed : item) } : null); this.finished(id); },
      error: (error: ApiFailure) => { this.error.set(error); this.finished(id); },
    });
  }
  private finished(id: string): void { this.marking.update(current => { const next = new Set(current); next.delete(id); return next; }); }
}
