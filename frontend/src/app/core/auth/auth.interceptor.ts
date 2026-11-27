import { HttpErrorResponse, HttpInterceptorFn, HttpResponse } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, map, throwError } from 'rxjs';
import { Session } from './session.service';
import { ApiFailure } from '../api/api-failure';

export const authInterceptor: HttpInterceptorFn = (request, next) => {
  if (!request.url.startsWith('/api/')) return next(request);
  const session = inject(Session);
  const router = inject(Router);
  const privateRequest = !/^\/api\/auth\/(login|register)(?:\?|$)/.test(request.url);
  const token = privateRequest ? session.validToken() : null;
  let outgoing = request.clone({ setHeaders: { 'X-Correlation-ID': crypto.randomUUID() } });
  if (token) outgoing = outgoing.clone({ setHeaders: { Authorization: `Bearer ${token}` } });
  return next(outgoing).pipe(
    map(event => {
      if (event instanceof HttpResponse && token && session.token() !== token) {
        throw new ApiFailure(0, null, 'A sessão mudou. Entre novamente para continuar.');
      }
      return event;
    }),
    catchError((error: unknown) => {
      if (privateRequest && token && error instanceof HttpErrorResponse && error.status === 401 && session.token() === token) {
        session.clearIfToken(token, 'expired');
        void router.navigate(['/entrar']);
      }
      return throwError(() => error);
    }),
  );
};
