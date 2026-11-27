import { formatMoney, isId, moneyCents, normaliseMoney } from './money';
import { dateFilters } from '../dates/date-filters';
import { createIntent, definitiveRejection } from '../operations/operation-intent';
import { ApiFailure } from '../api/api-failure';
import { safeReturnUrl } from '../auth/auth.guard';

describe('Exact decimal values and client invariants', () => {
  it.each([
    ['0,01', '0.01'], ['100', '100.00'], ['10.5', '10.50'], ['99999999999999999,99', '99999999999999999.99'],
  ])('normalizes %s without floating-point conversion', (input, expected) => expect(normaliseMoney(input, true)).toBe(expected));

  it.each(['-1', '1.000', '1,001', '1.234,56', '1e2', 'NaN', '100000000000000000', '0'])('rejects invalid operation amount %s', value => {
    expect(normaliseMoney(value, true)).toBeNull();
  });
  it('formats the maximum amount and computes cents exactly', () => {
    expect(formatMoney('99999999999999999.99')).toBe('R$ 99.999.999.999.999.999,99');
    expect(moneyCents('0.10') + moneyCents('0.20')).toBe(30n);
    expect(normaliseMoney('0')).toBe('0.00');
  });
  it('keeps int64 IDs as exact strings and rejects coercions', () => {
    expect(isId('9223372036854775807')).toBe(true);
    for (const value of ['0', '-1', '1.1', '1e2', '01', '9223372036854775808']) expect(isId(value)).toBe(false);
  });
  it('translates an inclusive UTC date range to a half-open interval', () => {
    expect(dateFilters('2026-11-27', '2026-11-27', 'TRANSFER')).toEqual({
      from: '2026-11-27T00:00:00.000Z', to: '2026-11-28T00:00:00.000Z', type: 'TRANSFER',
    });
    expect(() => dateFilters('2026-02-31', '', '')).toThrow();
    expect(() => dateFilters('2026-11-28', '2026-11-27', '')).toThrow();
    expect(() => dateFilters('', '9999-12-31', '')).toThrow();
  });
  it('freezes the original payload and does not change its key for retries', () => {
    const operation = { type: 'DEPOSIT' as const, sourceAccountId: null, destinationAccountId: '1', amount: '10.00' };
    const intent = createIntent(operation, '100000000001');
    operation.amount = '20.00';
    expect(intent.operation.amount).toBe('10.00');
    expect(Object.isFrozen(intent.operation)).toBe(true);
    expect(intent.key).toMatch(/^[0-9a-f-]{36}$/);
  });
  it('never treats network, 500, lock conflicts or key mismatch as proof of no effect', () => {
    for (const [status, code] of [[0, null], [500, 'INTERNAL_ERROR'], [409, 'TRANSACTION_CONFLICT'], [409, 'IDEMPOTENCY_KEY_REUSED']] as const) {
      expect(definitiveRejection(new ApiFailure(status, code, 'Fixture'))).toBe(false);
    }
    expect(definitiveRejection(new ApiFailure(409, 'ACCOUNT_INSUFFICIENT_FUNDS', 'Fixture'))).toBe(true);
  });
  it('does not allow external return URLs after login', () => {
    expect(safeReturnUrl('//example.com')).toBe('/inicio');
    expect(safeReturnUrl('https://example.com')).toBe('/inicio');
    expect(safeReturnUrl('/operacoes?conta=1')).toBe('/operacoes?conta=1');
  });
});
