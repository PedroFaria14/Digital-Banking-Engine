const MAXIMUM_CENTS = 9999999999999999999n;
const MAXIMUM_ID = 9223372036854775807n;

/** Decimal strings and bigint cents: no binary floating-point arithmetic for money. */
export function normaliseMoney(value: string, positive = false): string | null {
  const match = /^(0|[1-9]\d{0,16})(?:[.,](\d{1,2}))?$/.exec(value.trim());
  if (!match) return null;
  const fraction = (match[2] ?? '').padEnd(2, '0');
  const cents = BigInt(match[1] + fraction);
  if (cents > MAXIMUM_CENTS || (positive && cents === 0n)) return null;
  return `${match[1]}.${fraction}`;
}

export function moneyCents(value: string): bigint {
  const decimal = normaliseMoney(value);
  if (decimal === null) throw new Error('Invalid decimal amount');
  return BigInt(decimal.replace('.', ''));
}

export function formatMoney(value: string): string {
  const decimal = normaliseMoney(value);
  if (decimal === null) throw new Error('Invalid decimal amount');
  const [whole, fraction] = decimal.split('.');
  return `R$ ${new Intl.NumberFormat('pt-BR').format(BigInt(whole))},${fraction}`;
}

export function isId(value: string): boolean {
  return /^[1-9]\d{0,18}$/.test(value) && BigInt(value) <= MAXIMUM_ID;
}

export function formatCount(value: string): string { return new Intl.NumberFormat('pt-BR').format(BigInt(value)); }
