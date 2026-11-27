export type Id = string;
export type Decimal = string;
export type TransactionType = 'DEPOSIT' | 'WITHDRAWAL' | 'TRANSFER';
export interface Profile { id: Id; name: string; email: string; role: 'CUSTOMER'; createdAt: string; }
export interface Token { accessToken: string; tokenType: 'Bearer'; expiresIn: number; }
export interface Account { id: Id; number: string; balance: Decimal; status: 'ACTIVE' | 'INACTIVE'; createdAt: string; }
export interface Transaction {
  id: Id; type: TransactionType; sourceAccountId: Id | null; destinationAccountId: Id | null;
  amount: Decimal; occurredAt: string; status: 'COMPLETED';
}
export interface Notification { id: Id; transactionId: Id; message: string; readAt: string | null; createdAt: string; }
export interface Pagination { page: number; size: number; totalElements: string; totalPages: string; }
export interface Page<T> { data: T[]; pagination: Pagination; }
export interface Operation { type: TransactionType; sourceAccountId: Id | null; destinationAccountId: Id | null; amount: Decimal; }
export interface StatementFilters { from?: string; to?: string; type?: TransactionType; }
