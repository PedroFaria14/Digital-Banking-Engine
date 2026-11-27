import { test, expect } from '@playwright/test';
import { password } from './helpers';

// Runs last: this test deliberately exhausts the real proxy peer's login quota.
test('proxy autentica identidades distintas e sobrescreve cabeçalhos forjados', async ({ request }) => {
  const backend = process.env['E2E_BACKEND_URL'];
  const key = process.env['PROXY_SHARED_SECRET'];
  if (!backend || !key) throw new Error('Run this suite through npm run e2e.');
  const data = { email: 'nonexistent-proxy-fixture@example.com', password };
  const headers = (client: string) => ({ 'X-Finora-Proxy-Key': key, 'X-Finora-Client-IP': client });

  for (let attempt = 0; attempt < 10; attempt++) {
    const response = await request.post(`${backend}/api/auth/login`, { data, headers: headers('192.0.2.77') });
    expect(response.status()).toBe(401);
  }
  const blocked = await request.post(`${backend}/api/auth/login`, { data, headers: headers('192.0.2.77') });
  expect(blocked.status()).toBe(429);
  expect(blocked.headers()['retry-after']).toBeTruthy();
  const independent = await request.post(`${backend}/api/auth/login`, { data, headers: headers('192.0.2.78') });
  expect(independent.status()).toBe(401);

  const statuses: number[] = [];
  for (let attempt = 0; attempt < 11; attempt++) {
    const response = await request.post('/api/auth/login', { data, headers: {
      'X-Finora-Proxy-Key': 'forged', 'X-Finora-Client-IP': `198.51.100.${attempt}`,
      'X-Forwarded-For': `203.0.113.${attempt}`,
    } });
    statuses.push(response.status());
  }
  expect(statuses).toContain(429);
  expect(statuses.at(-1)).toBe(429);
});
