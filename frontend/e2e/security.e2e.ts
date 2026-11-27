import { randomUUID } from 'node:crypto';
import { APIRequestContext, test, expect } from '@playwright/test';
import { email, password } from './helpers';

async function customer(request: APIRequestContext, name: string) {
  const address = email(name);
  const registered = await request.post('/api/auth/register', { data: { name, email: address, password } });
  expect(registered.status()).toBe(201);
  const loggedIn = await request.post('/api/auth/login', { data: { email: address, password } });
  expect(loggedIn.status()).toBe(200);
  const headers = { Authorization: `Bearer ${(await loggedIn.json()).accessToken}` };
  const response = await request.post('/api/accounts', { headers, data: {} });
  expect(response.status()).toBe(201);
  return { headers, account: await response.json() as { id: number } };
}

test('autorização e rejeições preservam saldos e histórico reais', async ({ request }) => {
  const a = await customer(request, 'Cliente A');
  const b = await customer(request, 'Cliente B');
  const unauthorized = await request.get('/api/users/me');
  expect(unauthorized.status()).toBe(401);
  expect((await unauthorized.json()).code).toBe('AUTHENTICATION_REQUIRED');
  const invalidToken = await request.get('/api/users/me', { headers: { Authorization: 'Bearer invalid-test-token' } });
  expect(invalidToken.status()).toBe(401);
  expect((await invalidToken.json()).code).toBe('AUTH_INVALID_TOKEN');
  const foreign = await request.get(`/api/accounts/${b.account.id}`, { headers: a.headers });
  expect(foreign.status()).toBe(403);
  expect((await foreign.json()).code).toBe('ACCESS_DENIED');

  async function operation(data: object, key = randomUUID()) {
    return request.post('/api/transactions', { headers: { ...a.headers, 'Idempotency-Key': key }, data });
  }
  const invalidAmount = await operation({ type: 'DEPOSIT', destinationAccountId: a.account.id, amount: 0 });
  expect(invalidAmount.status()).toBe(400);
  const invalidBody = await invalidAmount.json();
  expect(invalidBody.code).toBe('VALIDATION_ERROR');
  expect(invalidBody.details.length).toBeGreaterThan(0);
  const insufficient = await operation({ type: 'WITHDRAWAL', sourceAccountId: a.account.id, amount: 1 });
  expect(insufficient.status()).toBe(409);
  expect((await insufficient.json()).code).toBe('ACCOUNT_INSUFFICIENT_FUNDS');
  const foreignWithdrawal = await operation({ type: 'WITHDRAWAL', sourceAccountId: b.account.id, amount: 1 });
  expect(foreignWithdrawal.status()).toBe(403);
  expect((await foreignWithdrawal.json()).code).toBe('ACCESS_DENIED');
  const empty = await request.get(`/api/accounts/${a.account.id}/transactions`, { headers: a.headers });
  expect((await empty.json()).data).toHaveLength(0);

  const key = randomUUID();
  const deposit = { type: 'DEPOSIT', destinationAccountId: a.account.id, amount: 100 };
  const original = await operation(deposit, key);
  expect(original.status()).toBe(201);
  const replay = await operation(deposit, key);
  expect(replay.status()).toBe(201);
  expect((await replay.json()).id).toBe((await original.json()).id);
  const conflict = await operation({ ...deposit, amount: 101 }, key);
  expect(conflict.status()).toBe(409);
  expect((await conflict.json()).code).toBe('IDEMPOTENCY_KEY_REUSED');
  const ownBalance = await request.get(`/api/accounts/${a.account.id}`, { headers: a.headers });
  expect((await ownBalance.json()).balance).toBe(100);
  const foreignBalance = await request.get(`/api/accounts/${b.account.id}`, { headers: b.headers });
  expect((await foreignBalance.json()).balance).toBe(0);
  const history = await request.get(`/api/accounts/${a.account.id}/transactions`, { headers: a.headers });
  expect((await history.json()).data).toHaveLength(1);
});
