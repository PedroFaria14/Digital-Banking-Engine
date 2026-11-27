import { DestroyRef, signal } from '@angular/core';
import { Observable, Subscription } from 'rxjs';
import { ApiFailure, apiFailure } from '../api/api-failure';

/** Cancellable state for GET requests only. Never use this helper to retry financial writes. */
export class ReadState<T> {
  readonly value = signal<T | null>(null);
  readonly loading = signal(false);
  readonly error = signal<ApiFailure | null>(null);
  private pending: Subscription | null = null;

  constructor(destroy: DestroyRef) { destroy.onDestroy(() => this.pending?.unsubscribe()); }

  load(source: Observable<T>): void {
    this.pending?.unsubscribe();
    this.value.set(null); this.error.set(null); this.loading.set(true);
    this.pending = source.subscribe({
      next: value => { this.value.set(value); this.loading.set(false); },
      error: error => { this.error.set(apiFailure(error)); this.loading.set(false); },
    });
  }
}
