import { ApiFailure } from '../api/api-failure';
import { Operation } from '../api/models';

export interface OperationIntent { readonly key: string; readonly operation: Readonly<Operation>; readonly accountNumber: string; }
export function createIntent(operation: Operation, accountNumber: string): OperationIntent {
  return Object.freeze({ key: crypto.randomUUID(), operation: Object.freeze({ ...operation }), accountNumber });
}
export function definitiveRejection(error: ApiFailure): boolean {
  return [400, 403, 404].includes(error.status) || (error.status === 409 && [
    'ACCOUNT_INACTIVE', 'ACCOUNT_INSUFFICIENT_FUNDS', 'ACCOUNT_BALANCE_LIMIT_EXCEEDED',
  ].includes(error.code ?? ''));
}
