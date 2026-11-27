import { HttpClient, HttpHeaders, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { LosslessNumber, stringify } from 'lossless-json';
import { catchError, map, Observable, throwError, timeout } from 'rxjs';
import { Account, Id, Notification, Operation, Page, Profile, StatementFilters, Token, Transaction } from './models';
import { ContractError, decodeAccount, decodeNotification, decodePage, decodeProfile, decodeToken, decodeTransaction, parseResponse } from './contracts';
import { apiFailure } from './api-failure';
import { ApiFailure } from './api-failure';
import { isId, normaliseMoney } from '../money/money';

@Injectable({ providedIn: 'root' })
export class BankingApi {
  private readonly http = inject(HttpClient);

  register(name: string, email: string, password: string): Observable<Profile> {
    return this.request('POST', '/api/auth/register', decodeProfile, JSON.stringify({ name: name.trim(), email: email.trim(), password }));
  }
  login(email: string, password: string): Observable<Token> {
    return this.request('POST', '/api/auth/login', decodeToken, JSON.stringify({ email: email.trim(), password }));
  }
  profile(): Observable<Profile> { return this.request('GET', '/api/users/me', decodeProfile); }
  accounts(page = 0, size = 20): Observable<Page<Account>> {
    return this.request('GET', '/api/accounts', decodePage(decodeAccount), undefined, { page, size });
  }
  account(id: Id): Observable<Account> { return this.request('GET', `/api/accounts/${encodeURIComponent(id)}`, decodeAccount); }
  createAccount(): Observable<Account> { return this.request('POST', '/api/accounts', decodeAccount, '{}'); }
  statement(id: Id, page = 0, size = 20, filters: StatementFilters = {}): Observable<Page<Transaction>> {
    const query: Record<string, string | number> = { page, size };
    if (filters.from) query['from'] = filters.from;
    if (filters.to) query['to'] = filters.to;
    if (filters.type) query['type'] = filters.type;
    return this.request('GET', `/api/accounts/${encodeURIComponent(id)}/transactions`, decodePage(decodeTransaction), undefined, query);
  }
  notifications(page = 0, size = 20): Observable<Page<Notification>> {
    return this.request('GET', '/api/notifications', decodePage(decodeNotification), undefined, { page, size });
  }
  markRead(id: Id): Observable<Notification> { return this.request('PATCH', `/api/notifications/${encodeURIComponent(id)}/read`, decodeNotification, '{}'); }
  process(operation: Operation, key: string): Observable<Transaction> {
    const amount = normaliseMoney(operation.amount, true);
    if (amount === null || (operation.sourceAccountId !== null && !isId(operation.sourceAccountId))
        || (operation.destinationAccountId !== null && !isId(operation.destinationAccountId))) {
      return throwError(() => new ApiFailure(400, null, 'Confira o valor e os IDs das contas antes de enviar.'));
    }
    const body = stringify({ type: operation.type,
      sourceAccountId: operation.sourceAccountId === null ? null : new LosslessNumber(operation.sourceAccountId),
      destinationAccountId: operation.destinationAccountId === null ? null : new LosslessNumber(operation.destinationAccountId),
      amount: new LosslessNumber(amount) });
    return this.request('POST', '/api/transactions', value => {
      const result = decodeTransaction(value);
      if (result.type !== operation.type || result.sourceAccountId !== operation.sourceAccountId
          || result.destinationAccountId !== operation.destinationAccountId || result.amount !== amount) throw new ContractError();
      return result;
    }, body, undefined, key);
  }

  private request<T>(method: string, path: string, decoder: (value: unknown) => T, body?: string,
                     query?: Record<string, string | number>, key?: string): Observable<T> {
    let headers = new HttpHeaders({ Accept: 'application/json', 'Accept-Language': 'pt-BR' });
    if (body !== undefined) headers = headers.set('Content-Type', 'application/json');
    if (key) headers = headers.set('Idempotency-Key', key);
    return this.http.request(method, path, { body, headers, params: new HttpParams({ fromObject: query ?? {} }), responseType: 'text' }).pipe(
      timeout(20_000), map(value => parseResponse(value, decoder)), catchError(error => throwError(() => apiFailure(error))),
    );
  }
}
