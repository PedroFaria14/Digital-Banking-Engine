import { inject } from '@angular/core';
import { CanActivateChildFn, CanActivateFn, Router } from '@angular/router';
import { Session } from './session.service';

export const privateGuard: CanActivateChildFn = (_route, state) => {
  return inject(Session).validToken() ? true : inject(Router).createUrlTree(['/entrar'], { queryParams: { voltar: state.url } });
};
export const guestGuard: CanActivateFn = () => {
  const session = inject(Session);
  return session.validToken() && session.profile() ? inject(Router).createUrlTree(['/inicio']) : true;
};

export function safeReturnUrl(value: string | null): string {
  return value && /^\/(inicio|contas(?:\/[1-9]\d*)?|operacoes|extrato|notificacoes|perfil)(?:\?[^#]*)?$/.test(value) ? value : '/inicio';
}
