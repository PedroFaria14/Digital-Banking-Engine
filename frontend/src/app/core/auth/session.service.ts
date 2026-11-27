import { computed, DestroyRef, inject, Injectable, signal } from '@angular/core';
import { Profile, Token } from '../api/models';

type SessionReason = '' | 'expired' | 'logout';
@Injectable({ providedIn: 'root' })
export class Session {
  private readonly entry = signal<{ token: string; expiresAt: number } | null>(null);
  private timer: ReturnType<typeof setTimeout> | null = null;
  readonly token = computed(() => this.entry()?.token ?? null);
  readonly profile = signal<Profile | null>(null);
  readonly reason = signal<SessionReason>('');

  constructor() { inject(DestroyRef).onDestroy(() => this.cancelTimer()); }

  start(token: Token): void {
    this.cancelTimer();
    this.profile.set(null);
    this.reason.set('');
    this.entry.set({ token: token.accessToken, expiresAt: Date.now() + token.expiresIn * 1000 });
    this.timer = setTimeout(() => this.clearIfToken(token.accessToken, 'expired'), token.expiresIn * 1000);
  }
  validToken(): string | null {
    const value = this.entry();
    if (value && value.expiresAt <= Date.now()) { this.clear('expired'); return null; }
    return value?.token ?? null;
  }
  clear(reason: SessionReason = ''): void {
    this.cancelTimer();
    this.entry.set(null);
    this.profile.set(null);
    this.reason.set(reason);
  }
  clearIfToken(token: string, reason: SessionReason = ''): void { if (this.token() === token) this.clear(reason); }
  private cancelTimer(): void { if (this.timer !== null) clearTimeout(this.timer); this.timer = null; }
}
