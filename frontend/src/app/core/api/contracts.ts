import { isLosslessNumber, parse } from 'lossless-json';
import { Account, Notification, Page, Profile, Token, Transaction, TransactionType } from './models';
import { isId, normaliseMoney } from '../money/money';

export class ContractError extends Error {
  constructor() { super('A plataforma retornou uma resposta inesperada. Atualize ou tente novamente.'); }
}

function object(value: unknown): Record<string, unknown> {
  if (typeof value !== 'object' || value === null || Array.isArray(value)) throw new ContractError();
  return value as Record<string, unknown>;
}

function text(value: unknown): string {
  if (typeof value !== 'string') throw new ContractError();
  return value;
}

function numeric(value: unknown): string {
  if (!isLosslessNumber(value)) throw new ContractError();
  return value.value;
}

function integer(value: unknown, allowZero = false): string {
  const number = numeric(value);
  if ((allowZero && number === '0') || isId(number)) return number;
  throw new ContractError();
}

function safeInteger(value: unknown, minimum: number, maximum: number): number {
  const token = numeric(value);
  if (!/^\d+$/.test(token)) throw new ContractError();
  const number = Number(token);
  if (!Number.isSafeInteger(number) || number < minimum || number > maximum) throw new ContractError();
  return number;
}

function instant(value: unknown): string {
  const result = text(value);
  if (!result.includes('T') || !Number.isFinite(Date.parse(result))) throw new ContractError();
  return result;
}

function decimal(value: unknown, positive = false): string {
  const result = normaliseMoney(numeric(value), positive);
  if (result === null) throw new ContractError();
  return result;
}

function transactionType(value: unknown): TransactionType {
  if (value !== 'DEPOSIT' && value !== 'WITHDRAWAL' && value !== 'TRANSFER') throw new ContractError();
  return value;
}

export function parseResponse<T>(body: string, decoder: (value: unknown) => T): T {
  try { return decoder(parse(body)); } catch { throw new ContractError(); }
}

export function decodeProfile(value: unknown): Profile {
  const data = object(value);
  if (data['role'] !== 'CUSTOMER') throw new ContractError();
  return { id: integer(data['id']), name: text(data['name']), email: text(data['email']), role: 'CUSTOMER', createdAt: instant(data['createdAt']) };
}

export function decodeToken(value: unknown): Token {
  const data = object(value);
  const accessToken = text(data['accessToken']);
  if (!accessToken || data['tokenType'] !== 'Bearer') throw new ContractError();
  return { accessToken, tokenType: 'Bearer', expiresIn: safeInteger(data['expiresIn'], 1, 900) };
}

export function decodeAccount(value: unknown): Account {
  const data = object(value);
  if (data['status'] !== 'ACTIVE' && data['status'] !== 'INACTIVE') throw new ContractError();
  const number = text(data['number']);
  if (!/^\d{1,20}$/.test(number)) throw new ContractError();
  return { id: integer(data['id']), number, balance: decimal(data['balance']), status: data['status'], createdAt: instant(data['createdAt']) };
}

export function decodeTransaction(value: unknown): Transaction {
  const data = object(value);
  if (data['status'] !== 'COMPLETED') throw new ContractError();
  return {
    id: integer(data['id']), type: transactionType(data['type']),
    sourceAccountId: data['sourceAccountId'] === null ? null : integer(data['sourceAccountId']),
    destinationAccountId: data['destinationAccountId'] === null ? null : integer(data['destinationAccountId']),
    amount: decimal(data['amount'], true), occurredAt: instant(data['occurredAt']), status: 'COMPLETED',
  };
}

export function decodeNotification(value: unknown): Notification {
  const data = object(value);
  return { id: integer(data['id']), transactionId: integer(data['transactionId']), message: text(data['message']),
    readAt: data['readAt'] === null ? null : instant(data['readAt']), createdAt: instant(data['createdAt']) };
}

export function decodePage<T>(decoder: (value: unknown) => T): (value: unknown) => Page<T> {
  return value => {
    const data = object(value);
    const pagination = object(data['pagination']);
    if (!Array.isArray(data['data'])) throw new ContractError();
    const size = safeInteger(pagination['size'], 1, 100);
    if (data['data'].length > size) throw new ContractError();
    return { data: data['data'].map(decoder), pagination: {
      page: safeInteger(pagination['page'], 0, 10000), size,
      totalElements: integer(pagination['totalElements'], true), totalPages: integer(pagination['totalPages'], true),
    } };
  };
}
