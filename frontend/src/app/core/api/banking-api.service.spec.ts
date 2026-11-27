import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { BankingApi } from './banking-api.service';
import { decodeAccount, decodePage, parseResponse } from './contracts';

describe('BankingApi contracts', () => {
  let api: BankingApi;
  let http: HttpTestingController;
  const time = '2026-11-27T12:00:00Z';
  const key = '87ef2942-0320-4f41-8792-5e9a27524e0d';

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    api = TestBed.inject(BankingApi); http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());

  it('reads money and int64 values beyond Number.MAX_SAFE_INTEGER exactly', async () => {
    const result = firstValueFrom(api.account('9223372036854775807'));
    http.expectOne('/api/accounts/9223372036854775807').flush(`{"id":9223372036854775807,"number":"100000000001","balance":99999999999999999.99,"status":"ACTIVE","createdAt":"${time}"}`);
    expect((await result).balance).toBe('99999999999999999.99');
    expect((await result).id).toBe('9223372036854775807');
  });
  it('writes exact numeric JSON tokens rather than quoted strings or rounded doubles', async () => {
    const result = firstValueFrom(api.process({ type: 'DEPOSIT', sourceAccountId: null, destinationAccountId: '9223372036854775807', amount: '99999999999999999.99' }, key));
    const request = http.expectOne('/api/transactions');
    expect(request.request.body).toContain('"amount":99999999999999999.99');
    expect(request.request.body).toContain('"destinationAccountId":9223372036854775807');
    expect(request.request.headers.get('Idempotency-Key')).toBe(key);
    expect(request.request.headers.get('Content-Type')).toBe('application/json');
    request.flush(`{"id":1,"type":"DEPOSIT","sourceAccountId":null,"destinationAccountId":9223372036854775807,"amount":99999999999999999.99,"occurredAt":"${time}","status":"COMPLETED"}`);
    expect((await result).amount).toBe('99999999999999999.99');
  });
  it('rejects a success receipt for a different request', async () => {
    const result = firstValueFrom(api.process({ type: 'DEPOSIT', sourceAccountId: null, destinationAccountId: '1', amount: '10.00' }, key));
    const assertion = expect(result).rejects.toMatchObject({ status: 0 });
    http.expectOne('/api/transactions').flush(`{"id":1,"type":"DEPOSIT","sourceAccountId":null,"destinationAccountId":1,"amount":20.00,"occurredAt":"${time}","status":"COMPLETED"}`);
    await assertion;
  });
  it('normalizes semantic amount aliases and rejects invalid amounts before any request', async () => {
    await expect(firstValueFrom(api.process({ type: 'DEPOSIT', sourceAccountId: null, destinationAccountId: '1', amount: '1.001' }, key)))
      .rejects.toMatchObject({ status: 400 });
    http.expectNone('/api/transactions');
    const result = firstValueFrom(api.process({ type: 'DEPOSIT', sourceAccountId: null, destinationAccountId: '1', amount: '10.0' }, key));
    http.expectOne('/api/transactions').flush(`{"id":1,"type":"DEPOSIT","sourceAccountId":null,"destinationAccountId":1,"amount":10.00,"occurredAt":"${time}","status":"COMPLETED"}`);
    expect((await result).amount).toBe('10.00');
  });
  it('preserves only declared credential fields on registration', async () => {
    const result = firstValueFrom(api.register(' Ana ', ' ANA@example.com ', '  valid password  '));
    const request = http.expectOne('/api/auth/register');
    expect(JSON.parse(request.request.body)).toEqual({ name: 'Ana', email: 'ANA@example.com', password: '  valid password  ' });
    request.flush(`{"id":1,"name":"Ana","email":"ana@example.com","role":"CUSTOMER","createdAt":"${time}"}`);
    expect((await result).name).toBe('Ana');
  });
  it('parses catalogued validation details without exposing HTML from a proxy error', async () => {
    const result = firstValueFrom(api.createAccount());
    const assertion = expect(result).rejects.toMatchObject({ status: 503, message: 'Não foi possível concluir a solicitação. Tente novamente mais tarde.' });
    http.expectOne('/api/accounts').flush('<html>internal private proxy configuration</html>', { status: 503, statusText: 'Unavailable' });
    await assertion;
  });
  it('sends period filters through encoded query parameters and keeps pagination bounded by the API contract', async () => {
    const result = firstValueFrom(api.statement('1', 0, 10, { from: '2026-11-27T00:00:00.000Z', type: 'TRANSFER' }));
    const request = http.expectOne(req => req.url === '/api/accounts/1/transactions');
    expect(request.request.params.get('from')).toBe('2026-11-27T00:00:00.000Z');
    request.flush('{"data":[],"pagination":{"page":0,"size":10,"totalElements":0,"totalPages":0}}');
    expect((await result).pagination.totalElements).toBe('0');
  });
  it('does not silently accept invalid monetary or paging data', () => {
    expect(() => parseResponse(`{"id":1,"number":"1","balance":"1.00","status":"ACTIVE","createdAt":"${time}"}`, decodeAccount)).toThrow();
    expect(() => parseResponse('{"data":[],"pagination":{"page":0,"size":101,"totalElements":0,"totalPages":0}}', decodePage(decodeAccount))).toThrow();
  });
});
