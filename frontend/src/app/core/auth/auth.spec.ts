import { HttpClient, HttpErrorResponse, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { firstValueFrom, of, Subject } from 'rxjs';
import { BankingApi } from '../api/banking-api.service';
import { Profile } from '../api/models';
import { authInterceptor } from './auth.interceptor';
import { AuthService } from './auth.service';
import { Session } from './session.service';

const profile: Profile = { id: '1', name: 'Fixture', email: 'fixture@example.com', role: 'CUSTOMER', createdAt: '2026-11-27T12:00:00Z' };
describe('Memory-only session and authentication', () => {
  afterEach(() => { TestBed.resetTestingModule(); vi.useRealTimers(); });
  it('expires and clears the profile without writing browser storage', async () => {
    vi.useFakeTimers();
    TestBed.configureTestingModule({});
    const session = TestBed.inject(Session);
    session.start({ accessToken: 'test-token', tokenType: 'Bearer', expiresIn: 1 }); session.profile.set(profile);
    expect(session.validToken()).toBe('test-token');
    expect(localStorage.length).toBe(0); expect(sessionStorage.length).toBe(0);
    await vi.advanceTimersByTimeAsync(1001);
    expect(session.validToken()).toBeNull(); expect(session.profile()).toBeNull(); expect(session.reason()).toBe('expired');
  });
  it('does not let an old failure clear a newer session', () => {
    const session = TestBed.inject(Session);
    session.start({ accessToken: 'new-token', tokenType: 'Bearer', expiresIn: 900 });
    session.clearIfToken('old-token', 'expired');
    expect(session.validToken()).toBe('new-token');
  });
  it('clears a partial login when profile loading is cancelled', () => {
    const pending = new Subject<Profile>();
    TestBed.configureTestingModule({ providers: [{ provide: BankingApi, useValue: {
      login: () => of({ accessToken: 'test-token', tokenType: 'Bearer', expiresIn: 900 }), profile: () => pending.asObservable(),
    } }] });
    const session = TestBed.inject(Session);
    const subscription = TestBed.inject(AuthService).login('fixture@example.com', 'fixture password').subscribe();
    expect(session.validToken()).toBe('test-token');
    subscription.unsubscribe();
    expect(session.validToken()).toBeNull(); expect(session.profile()).toBeNull();
  });
  it('keeps a confirmed login until explicit logout', () => {
    TestBed.configureTestingModule({ providers: [{ provide: BankingApi, useValue: {
      login: () => of({ accessToken: 'test-token', tokenType: 'Bearer', expiresIn: 900 }), profile: () => of(profile),
    } }] });
    TestBed.inject(AuthService).login('fixture@example.com', 'fixture password').subscribe();
    const session = TestBed.inject(Session);
    expect(session.profile()).toEqual(profile); expect(session.validToken()).toBe('test-token');
    session.clear('logout'); expect(session.validToken()).toBeNull();
  });
});

describe('Authentication interceptor boundaries', () => {
  let client: HttpClient;
  let http: HttpTestingController;
  let session: Session;
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(withInterceptors([authInterceptor])), provideHttpClientTesting()] });
    client = TestBed.inject(HttpClient); http = TestBed.inject(HttpTestingController); session = TestBed.inject(Session);
    vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    session.start({ accessToken: 'private-token', tokenType: 'Bearer', expiresIn: 900 }); session.profile.set(profile);
  });
  afterEach(() => { http.verify(); TestBed.resetTestingModule(); });
  it('attaches Bearer and a diagnostic UUID only to same-origin private API requests', async () => {
    const privateResult = firstValueFrom(client.get('/api/users/me'));
    const request = http.expectOne('/api/users/me');
    expect(request.request.headers.get('Authorization')).toBe('Bearer private-token');
    expect(request.request.headers.get('X-Correlation-ID')).toMatch(/^[0-9a-f-]{36}$/);
    request.flush({}); await privateResult;
    for (const url of ['/api/auth/login', '/api/auth/register', '/actuator/health/readiness', 'https://example.com/api/users/me']) {
      const result = firstValueFrom(client.get(url)); const publicRequest = http.expectOne(url);
      expect(publicRequest.request.headers.has('Authorization')).toBe(false); publicRequest.flush({}); await result;
    }
  });
  it('expires the current private session on 401', async () => {
    const result = firstValueFrom(client.get('/api/notifications'));
    const assertion = expect(result).rejects.toBeInstanceOf(HttpErrorResponse);
    http.expectOne('/api/notifications').flush({}, { status: 401, statusText: 'Unauthorized' });
    await assertion; expect(session.token()).toBeNull(); expect(session.reason()).toBe('expired');
  });
  it('does not expire a newer token when a stale request fails', async () => {
    const result = firstValueFrom(client.get('/api/notifications'));
    const assertion = expect(result).rejects.toBeInstanceOf(HttpErrorResponse);
    session.start({ accessToken: 'new-token', tokenType: 'Bearer', expiresIn: 900 });
    http.expectOne('/api/notifications').flush({}, { status: 401, statusText: 'Unauthorized' });
    await assertion; expect(session.token()).toBe('new-token');
  });
  it('rejects old successful data after a session change', async () => {
    const result = firstValueFrom(client.get('/api/accounts'));
    const assertion = expect(result).rejects.toMatchObject({ message: 'A sessão mudou. Entre novamente para continuar.' });
    session.start({ accessToken: 'new-token', tokenType: 'Bearer', expiresIn: 900 });
    http.expectOne('/api/accounts').flush({ privateOldData: true }); await assertion;
  });
});
