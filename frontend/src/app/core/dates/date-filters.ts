import { StatementFilters, TransactionType } from '../api/models';

/** Date inputs are explicitly UTC; the inclusive final day becomes an exclusive next-day bound. */
export function dateFilters(from: string, through: string, type: '' | TransactionType): StatementFilters {
  const result: StatementFilters = {};
  function midnight(value: string): Date {
    if (!/^\d{4}-\d{2}-\d{2}$/.test(value)) throw new Error('Escolha datas válidas para o período.');
    const date = new Date(`${value}T00:00:00Z`);
    if (!Number.isFinite(date.getTime()) || date.toISOString().slice(0, 10) !== value || value.startsWith('0000')) {
      throw new Error('Escolha datas válidas para o período.');
    }
    return date;
  }
  if (from) result.from = midnight(from).toISOString();
  if (through) {
    const last = midnight(through);
    last.setUTCDate(last.getUTCDate() + 1);
    if (last.getUTCFullYear() > 9999) throw new Error('A data final ultrapassa o intervalo aceito.');
    result.to = last.toISOString();
  }
  if (from && through && from > through) throw new Error('A data inicial deve ser anterior ou igual à data final.');
  if (type) result.type = type;
  return result;
}
