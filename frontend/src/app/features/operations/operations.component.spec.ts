import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { of, Subject, throwError } from 'rxjs';
import { BankingApi } from '../../core/api/banking-api.service';
import { ApiFailure } from '../../core/api/api-failure';
import { Account, Transaction } from '../../core/api/models';
import { Session } from '../../core/auth/session.service';
import { PendingWork } from '../../core/operations/pending-work.service';
import { OperationsComponent } from './operations.component';

describe('Operation confirmation and ambiguous outcomes', () => {
  let fixture: ComponentFixture<OperationsComponent>;
  let api: { accounts: ReturnType<typeof vi.fn>; account: ReturnType<typeof vi.fn>; process: ReturnType<typeof vi.fn> };
  const account: Account = { id: '1', number: '100000000001', balance: '100.00', status: 'ACTIVE', createdAt: '2026-11-27T12:00:00Z' };
  const receipt: Transaction = { id: '7', type: 'DEPOSIT', sourceAccountId: null, destinationAccountId: '1', amount: '10.00', status: 'COMPLETED', occurredAt: '2026-11-27T12:00:00Z' };

  beforeEach(async () => {
    api = {
      accounts: vi.fn(() => of({ data: [account], pagination: { page: 0, size: 100, totalElements: '1', totalPages: '1' } })),
      account: vi.fn(() => of(account)), process: vi.fn(() => of(receipt)),
    };
    await TestBed.configureTestingModule({ imports: [OperationsComponent], providers: [provideRouter([]),
      { provide: BankingApi, useValue: api }, { provide: ActivatedRoute, useValue: { queryParamMap: of(convertToParamMap({})) } },
    ] }).compileComponents();
    TestBed.inject(Session).start({ accessToken: 'test-only-token', tokenType: 'Bearer', expiresIn: 900 });
    fixture = TestBed.createComponent(OperationsComponent);
    fixture.detectChanges(); await fixture.whenStable(); fixture.detectChanges();
  });
  afterEach(() => { fixture.destroy(); TestBed.resetTestingModule(); vi.restoreAllMocks(); });

  function page(): HTMLElement { return fixture.nativeElement as HTMLElement; }
  function button(text: string): HTMLButtonElement {
    const value = [...page().querySelectorAll<HTMLButtonElement>('button')].find(item => item.textContent?.includes(text));
    if (!value) throw new Error(`Missing UI button: ${text}`);
    return value;
  }
  function review(): void {
    const amount = page().querySelector<HTMLInputElement>('#operation-amount')!;
    amount.value = '10,00'; amount.dispatchEvent(new Event('input', { bubbles: true }));
    page().querySelector('form')!.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
    fixture.detectChanges();
  }

  it('does not send before confirmation and ignores a duplicate confirmation click', () => {
    const pending = new Subject<Transaction>(); api.process.mockReturnValue(pending.asObservable());
    review(); expect(api.process).not.toHaveBeenCalled();
    const confirm = button('Confirmar depósito'); confirm.click(); confirm.click(); fixture.detectChanges();
    expect(api.process).toHaveBeenCalledTimes(1);
    expect(TestBed.inject(PendingWork).status()).toBe('sending');
    expect(fixture.componentInstance.canLeave()).toBe(false);
    fixture.detectChanges();
    expect(page().textContent).toContain('Aguarde a resposta');
    fixture.destroy(); expect(pending.observed).toBe(false);
  });
  it('reuses the original key and immutable payload after a lost response', () => {
    api.process.mockReturnValueOnce(throwError(() => new ApiFailure(0, null, 'Network fixture'))).mockReturnValueOnce(of(receipt));
    review(); button('Confirmar depósito').click(); fixture.detectChanges();
    expect(page().textContent).toContain('Resultado ainda não confirmado');
    expect(page().querySelector('#operation-amount')).toBeNull();
    expect(TestBed.inject(PendingWork).status()).toBe('uncertain');
    const [originalPayload, originalKey] = api.process.mock.calls[0];
    button('Tentar com a mesma chave').click(); fixture.detectChanges();
    expect(api.process.mock.calls[1]).toEqual([originalPayload, originalKey]);
    expect(page().textContent).toContain('Tudo certo por aqui.');
    expect(TestBed.inject(PendingWork).status()).toBe('idle');
  });
  it('keeps the same intent on a lock conflict instead of silently creating a new one', () => {
    api.process.mockReturnValue(throwError(() => new ApiFailure(409, 'TRANSACTION_CONFLICT', 'Conflict fixture')));
    review(); button('Confirmar depósito').click(); fixture.detectChanges();
    expect(page().textContent).toContain('Resultado ainda não confirmado');
    const key = api.process.mock.calls[0][1];
    button('Tentar com a mesma chave').click(); fixture.detectChanges();
    expect(api.process.mock.calls[1][1]).toBe(key);
  });
  it('allows correction only after a definitive rejection', () => {
    api.process.mockReturnValue(throwError(() => new ApiFailure(409, 'ACCOUNT_INSUFFICIENT_FUNDS', 'Saldo insuficiente.')));
    review(); button('Confirmar depósito').click(); fixture.detectChanges();
    expect(page().textContent).toContain('A operação foi rejeitada');
    button('Corrigir dados').click(); fixture.detectChanges();
    expect(page().querySelector('#operation-amount')).not.toBeNull();
    expect(api.process).toHaveBeenCalledTimes(1);
  });
  it('warns before discarding an unconfirmed key and permits security-driven session exit', () => {
    api.process.mockReturnValue(throwError(() => new ApiFailure(500, 'INTERNAL_ERROR', 'Fixture')));
    review(); button('Confirmar depósito').click(); fixture.detectChanges();
    const confirm = vi.spyOn(window, 'confirm').mockReturnValue(false);
    expect(fixture.componentInstance.canLeave()).toBe(false); expect(confirm).toHaveBeenCalled();
    TestBed.inject(Session).clear('expired');
    expect(fixture.componentInstance.canLeave()).toBe(true);
  });
});
