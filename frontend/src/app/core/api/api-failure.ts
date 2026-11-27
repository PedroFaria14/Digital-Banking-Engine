import { HttpErrorResponse } from '@angular/common/http';
import { TimeoutError } from 'rxjs';
import { ContractError } from './contracts';

export interface FieldViolation { field: string; message: string; }
export class ApiFailure extends Error {
  constructor(readonly status: number, readonly code: string | null, message: string,
              readonly details: FieldViolation[] = [], readonly reference: string | null = null,
              readonly retryAfter: number | null = null) { super(message); }
}

function record(value: unknown): value is Record<string, unknown> { return typeof value === 'object' && value !== null; }

export function apiFailure(error: unknown): ApiFailure {
  if (error instanceof ApiFailure) return error;
  if (error instanceof ContractError) return new ApiFailure(0, null, error.message);
  if (error instanceof TimeoutError) return new ApiFailure(0, null, 'A resposta demorou mais que o esperado. Confira sua conexão.');
  if (error instanceof HttpErrorResponse) {
    let body: unknown = error.error;
    if (typeof body === 'string') { try { body = JSON.parse(body) as unknown; } catch { body = null; } }
    const code = record(body) && typeof body['code'] === 'string' ? body['code'] : null;
    const message = record(body) && typeof body['message'] === 'string' ? body['message']
      : error.status === 0 ? 'Não foi possível conectar à plataforma. Confira sua conexão e tente novamente.'
      : 'Não foi possível concluir a solicitação. Tente novamente mais tarde.';
    const details: FieldViolation[] = record(body) && Array.isArray(body['details']) ? body['details']
      .filter((item: unknown): item is Record<string, unknown> => record(item) && typeof item['field'] === 'string' && typeof item['message'] === 'string')
      .map(item => ({ field: item['field'] as string, message: item['message'] as string })) : [];
    const retryHeader = error.headers.get('Retry-After');
    const retryAfter = retryHeader && /^\d{1,5}$/.test(retryHeader) ? Number(retryHeader) : null;
    const reference = error.headers.get('X-Correlation-ID');
    return new ApiFailure(error.status, code, message, details,
      reference && /^[0-9a-f-]{36}$/i.test(reference) ? reference : null, retryAfter);
  }
  return new ApiFailure(0, null, 'Não foi possível concluir a solicitação. Tente novamente.');
}
