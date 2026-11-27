import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { of, Subject } from 'rxjs';
import { routes } from '../../app.routes';
import { BankingApi } from '../api/banking-api.service';
import { ApiFailure } from '../api/api-failure';
import { Account, Transaction } from '../api/models';
import { Session } from '../auth/session.service';

describe('Account route changes and financial intention protection', () => {
  let harness: RouterTestingHarness;
  let router: Router;
  let api: { account: ReturnType<typeof vi.fn>; accounts: ReturnType<typeof vi.fn>;
    statement: ReturnType<typeof vi.fn>; process: ReturnType<typeof vi.fn>; notifications: ReturnType<typeof vi.fn> };
  const accounts: Account[] = ['1', '2'].map(id => ({ id, number: `10000000000${id}`,
    balance: '100.00', status: 'ACTIVE', createdAt: '2026-11-27T12:00:00Z' }));
  const empty = { data: [], pagination: { page: 0, size: 10, totalElements: '0', totalPages: '0' } };

  beforeEach(async () => {
    api = {
      account: vi.fn((id: string) => of(accounts.find(account => account.id === id)!)),
      accounts: vi.fn(() => of({ data: accounts, pagination: { page: 0, size: 100, totalElements: '2', totalPages: '1' } })),
      statement: vi.fn(() => of(empty)), process: vi.fn(), notifications: vi.fn(() => of(empty)),
    };
    TestBed.configureTestingModule({ providers: [provideRouter(routes), { provide: BankingApi, useValue: api }] });
    TestBed.inject(Session).start({ accessToken: 'navigation-fixture', tokenType: 'Bearer', expiresIn: 900 });
    router = TestBed.inject(Router);
    harness = await RouterTestingHarness.create();
  });
  afterEach(() => { TestBed.resetTestingModule(); vi.restoreAllMocks(); });

  async function navigate(url: string): Promise<void> {
    await harness.navigateByUrl(url);
    await harness.fixture.whenStable(); harness.detectChanges();
  }
  function page(): HTMLElement { return harness.routeNativeElement!; }
  function click(label: string): void {
    const button = [...page().querySelectorAll<HTMLButtonElement>('button')].find(item => item.textContent?.includes(label));
    if (!button) throw new Error(`Missing button: ${label}`);
    button.click(); harness.detectChanges();
  }
  async function startPending(): Promise<Subject<Transaction>> {
    const pending = new Subject<Transaction>();
    api.process.mockReturnValue(pending.asObservable());
    await navigate('/operacoes?conta=1');
    const amount = page().querySelector<HTMLInputElement>('#operation-amount')!;
    amount.value = '10,00'; amount.dispatchEvent(new Event('input', { bubbles: true }));
    page().querySelector('form')!.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
    harness.detectChanges(); click('Confirmar depósito');
    return pending;
  }

  it('reloads account details and action links when the router reuses the component', async () => {
    await navigate('/contas/1');
    await navigate('/contas/2');
    expect(page().querySelector('.balance-label')?.textContent).toContain(accounts[1].number);
    expect(page().querySelector<HTMLAnchorElement>('.balance-card a[href^="/operacoes"]')?.getAttribute('href')).toBe('/operacoes?conta=2');
    expect(api.account).toHaveBeenLastCalledWith('2');
    expect(api.statement).toHaveBeenLastCalledWith('2', 0, 5);
  });
  it('reloads the statement for a new route account instead of retaining old data', async () => {
    await navigate('/extrato?conta=1');
    await navigate('/extrato?conta=2');
    expect(page().querySelector<HTMLSelectElement>('#account-picker')?.value).toBe('2');
    expect(api.statement).toHaveBeenLastCalledWith('2', 0, 10, {});
  });
  it('updates account and operation type together when query parameters change', async () => {
    await navigate('/operacoes?conta=1');
    await navigate('/operacoes?conta=2&tipo=WITHDRAWAL');
    expect(page().querySelector<HTMLSelectElement>('#account-picker')?.value).toBe('2');
    expect(page().querySelector<HTMLSelectElement>('#operation-type')?.value).toBe('WITHDRAWAL');
    expect(api.account).toHaveBeenLastCalledWith('2');
  });
  it('blocks query navigation during sending and preserves the original uncertain retry', async () => {
    const pending = await startPending();
    expect(await router.navigateByUrl('/operacoes?conta=2&tipo=WITHDRAWAL')).toBe(false);
    expect(router.url).toBe('/operacoes?conta=1');
    pending.error(new ApiFailure(0, null, 'Lost response fixture')); harness.detectChanges();
    const confirm = vi.spyOn(window, 'confirm').mockReturnValue(false);
    expect(await router.navigateByUrl('/operacoes?conta=2')).toBe(false);
    expect(confirm).toHaveBeenCalled();
    expect(router.url).toBe('/operacoes?conta=1');
    const original = api.process.mock.calls[0];
    api.process.mockReturnValue(of({ id: '1', type: 'DEPOSIT', sourceAccountId: null, destinationAccountId: '1',
      amount: '10.00', status: 'COMPLETED', occurredAt: '2026-11-27T12:00:00Z' }));
    click('Tentar com a mesma chave');
    expect(api.process.mock.calls[1]).toEqual(original);
    expect(page().textContent).toContain('Tudo certo por aqui.');
  });
  it('discards an uncertain intention only after explicit consent to change route', async () => {
    const pending = await startPending();
    pending.error(new ApiFailure(0, null, 'Lost response fixture')); harness.detectChanges();
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    await navigate('/operacoes?conta=2&tipo=WITHDRAWAL');
    expect(page().querySelector<HTMLSelectElement>('#account-picker')?.value).toBe('2');
    expect(page().querySelector<HTMLSelectElement>('#operation-type')?.value).toBe('WITHDRAWAL');
    expect(page().querySelector<HTMLInputElement>('#operation-amount')?.value).toBe('');
    expect(api.process).toHaveBeenCalledTimes(1);
  });
});
