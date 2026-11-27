import { Injectable, signal } from '@angular/core';

/** Navigation hint only; no token or financial payload is retained here. */
@Injectable({ providedIn: 'root' })
export class PendingWork { readonly status = signal<'idle' | 'sending' | 'uncertain'>('idle'); }
