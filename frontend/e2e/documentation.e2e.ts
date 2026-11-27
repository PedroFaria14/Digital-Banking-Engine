import { readFile } from 'node:fs/promises';
import path from 'node:path';
import { test, expect } from '@playwright/test';
import { layouts } from './helpers';

test('Swagger local usa o contrato único e não libera as APIs privadas', async ({ page, request, baseURL }, info) => {
  const external: string[] = [];
  page.on('request', r => { if (new URL(r.url()).origin !== baseURL) external.push(r.url()); });
  await page.goto('/docs/?url=https://example.invalid/override.yaml');
  await expect(page.locator('.swagger-ui .opblock')).toHaveCount(12);
  const contract = await request.get('/docs/openapi.yaml');
  expect(contract.status()).toBe(200);
  expect((await contract.body()).equals(await readFile(path.resolve('../docs/openapi.yaml')))).toBe(true);
  const privateResponse = await request.get('/api/accounts');
  expect(privateResponse.status()).toBe(401);
  expect((await privateResponse.json()).code).toBe('AUTHENTICATION_REQUIRED');
  expect((await request.post('/docs/index.html')).status()).toBe(401);
  const readiness = page.locator('#operations-Health-getReadiness');
  await readiness.locator('.opblock-summary-control').click();
  await readiness.getByRole('button', { name: 'Try it out', exact: true }).click();
  const response = page.waitForResponse(r => r.url().endsWith('/actuator/health/readiness'));
  await readiness.getByRole('button', { name: 'Execute', exact: true }).click();
  expect((await response).status()).toBe(200);
  await expect(readiness.locator('.live-responses-table .response-col_status:not(.col_header)')).toHaveText('200');

  await page.locator('.scheme-container button.authorize').click();
  await page.locator('.auth-container input').fill('test-only-invalid-token');
  await page.locator('.auth-container button.authorize').click();
  await page.locator('.dialog-ux .btn-done').click();
  expect(await page.evaluate(() => localStorage.length === 0 && sessionStorage.length === 0)).toBe(true);
  await page.reload();
  await expect(page.locator('.swagger-ui .opblock')).toHaveCount(12);
  await page.locator('.scheme-container button.authorize').click();
  await expect(page.locator('.auth-container input')).toHaveValue('');
  await page.locator('.dialog-ux .btn-done').click();
  expect(external).toEqual([]);
  await layouts(page, 'swagger', info);
});
