import { ChangeDetectionStrategy, Component, DestroyRef, effect, HostListener, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter } from 'rxjs';
import { Session } from '../../core/auth/session.service';
import { PendingWork } from '../../core/operations/pending-work.service';
import { IconComponent, IconName } from '../../shared/icon.component';

@Component({
  selector: 'app-shell', imports: [RouterOutlet, RouterLink, RouterLinkActive, IconComponent],
  templateUrl: './shell.component.html', styleUrl: './shell.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ShellComponent {
  protected readonly session = inject(Session);
  private readonly router = inject(Router);
  private readonly pending = inject(PendingWork);
  protected readonly links: { path: string; label: string; icon: IconName }[] = [
    { path: '/inicio', label: 'Visão geral', icon: 'grid' }, { path: '/contas', label: 'Minhas contas', icon: 'wallet' },
    { path: '/operacoes', label: 'Operações', icon: 'arrows' }, { path: '/extrato', label: 'Extrato', icon: 'file' },
    { path: '/notificacoes', label: 'Notificações', icon: 'bell' }, { path: '/perfil', label: 'Meu perfil', icon: 'user' },
  ];

  constructor() {
    effect(() => { if (!this.session.token()) void this.router.navigate(['/entrar']); });
    this.router.events.pipe(filter(event => event instanceof NavigationEnd), takeUntilDestroyed(inject(DestroyRef)))
      .subscribe(() => requestAnimationFrame(() => document.querySelector<HTMLElement>('#app-main h1')?.focus()));
  }
  protected initials(): string { return (this.session.profile()?.name ?? 'Cliente').split(/\s+/).slice(0, 2).map(part => Array.from(part)[0]).join('').toUpperCase(); }
  protected logout(): void {
    if (this.pending.status() === 'sending') { window.alert('Aguarde a resposta da operação antes de sair.'); return; }
    if (this.pending.status() === 'uncertain' && !window.confirm('O resultado da operação ainda não foi confirmado. Sair perde a chave em memória; confira o extrato antes de enviar outra operação. Deseja sair?')) return;
    this.session.clear('logout');
  }
  @HostListener('window:focus') checkExpiration(): void { this.session.validToken(); }
}
