import { test, expect } from '@playwright/test';
import { confirm, createAccount, email, layouts, login, nav, password, register, review } from './helpers';

test('jornada bancária real, idempotência, precisão e sessão', async ({ page, browser }, info) => {
  const errors: string[] = [];
  page.on('pageerror', error => errors.push(error.message));
  const address = email('clara');
  await page.goto('/inicio');
  await expect(page).toHaveURL(/\/entrar/);
  await layouts(page, 'login', info);
  await register(page, 'Clara Almeida', address);
  const account = await createAccount(page);
  await layouts(page, 'accounts', info);
  await nav(page, 'Operações');
  await page.locator('#account-picker').selectOption(String(account.id));
  await expect(page.locator('.account-snapshot')).toBeVisible();
  await layouts(page, 'operations', info);

  let key: string | undefined;
  let body: string | null = null;
  await page.route('**/api/transactions', async route => {
    key = route.request().headers()['idempotency-key'];
    body = route.request().postData();
    const committed = await route.fetch();
    expect(committed.status()).toBe(201);
    await route.abort('failed');
  }, { times: 1 });
  await review(page, 'DEPOSIT', '100,00');
  await page.getByRole('button', { name: 'Confirmar depósito', exact: true }).click();
  await expect(page.getByRole('heading', { name: 'Resultado ainda não confirmado', exact: true })).toBeVisible();
  await expect(page.locator('#operation-amount')).toHaveCount(0);
  page.once('dialog', dialog => dialog.dismiss());
  await nav(page, 'Extrato');
  await expect(page).toHaveURL(/\/operacoes$/);
  const retry = page.waitForRequest(r => r.url().endsWith('/api/transactions') && r.method() === 'POST');
  await page.getByRole('button', { name: 'Tentar com a mesma chave', exact: true }).click();
  const repeated = await retry;
  // Compare booleans so a failing assertion cannot print request payloads/headers.
  expect(repeated.headers()['idempotency-key'] === key).toBe(true);
  expect(repeated.postData() === body).toBe(true);
  await expect(page.getByRole('heading', { name: 'Tudo certo por aqui.', exact: true })).toBeVisible();
  await page.getByRole('link', { name: 'Ver no extrato', exact: true }).click();
  await expect(page.getByRole('cell', { name: /Depósito/ })).toBeVisible();
  await expect(page.locator('.data-table tbody tr')).toHaveCount(1);

  await nav(page, 'Operações');
  await review(page, 'WITHDRAWAL', '30,00');
  await confirm(page, 'Confirmar saque');
  const recipientContext = await browser.newContext({ baseURL: process.env['E2E_BASE_URL'] });
  try {
    const recipient = await recipientContext.newPage();
    recipient.on('pageerror', error => errors.push(error.message));
    await register(recipient, 'Bruno Santos', email('bruno'));
    const destination = await createAccount(recipient);
    await page.getByRole('button', { name: 'Nova operação', exact: true }).click();
    await review(page, 'TRANSFER', '20,00', destination.id);
    await confirm(page, 'Confirmar transferência');
    await nav(recipient, 'Visão geral');
    await expect(recipient.locator('[data-testid="dashboard-balance"]').getByText('R$ 20,00', { exact: true })).toBeVisible();
  } finally { await recipientContext.close(); }

  await nav(page, 'Visão geral');
  await expect(page.locator('[data-testid="dashboard-balance"]').getByText('R$ 50,00', { exact: true })).toBeVisible();
  await layouts(page, 'dashboard', info);
  await page.setViewportSize({ width: 390, height: 1000 });
  const table = page.locator('.table-scroll');
  expect(await table.evaluate(e => e.scrollWidth > e.clientWidth)).toBe(true);
  await table.evaluate(e => { e.scrollLeft = e.scrollWidth; });
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth)).toBe(true);

  await nav(page, 'Minhas contas');
  await page.getByRole('article', { name: `Conta ${account.number}`, exact: true }).getByRole('link', { name: 'Detalhes', exact: true }).click();
  await expect(page.getByText('R$ 50,00', { exact: true })).toBeVisible();
  await layouts(page, 'account-detail', info);
  await nav(page, 'Extrato');
  await expect(page.getByRole('cell', { name: /Depósito/ })).toBeVisible();
  await page.locator('#statement-type').selectOption('TRANSFER');
  const filtered = page.waitForResponse(r => r.url().includes('type=TRANSFER') && r.status() === 200);
  await page.getByRole('button', { name: 'Aplicar filtros', exact: true }).click();
  await filtered;
  await expect(page.locator('.data-table tbody tr')).toHaveCount(1);
  await expect(page.getByRole('cell', { name: /Transferência/ })).toBeVisible();
  await layouts(page, 'statement', info);
  await nav(page, 'Notificações');
  await expect(page.getByText('Não lidas nesta página: 3', { exact: true })).toBeVisible();
  const reading = page.waitForResponse(r => /\/notifications\/\d+\/read$/.test(r.url()) && r.status() === 200);
  await page.getByRole('button', { name: 'Marcar como lida', exact: true }).first().click();
  expect(Boolean((await (await reading).json()).readAt)).toBe(true);
  await expect(page.getByText('Não lidas nesta página: 2', { exact: true })).toBeVisible();
  await layouts(page, 'notifications', info);
  await nav(page, 'Meu perfil');
  await expect(page.getByText(address, { exact: true })).toBeVisible();
  expect((await page.locator('body').innerText()).includes(password)).toBe(false);
  await layouts(page, 'profile', info);

  const largeAccount = await createAccount(page);
  await page.getByRole('article', { name: `Conta ${largeAccount.number}`, exact: true }).getByRole('link', { name: 'Movimentar', exact: true }).click();
  await review(page, 'DEPOSIT', '9007199254740993,01');
  await expect(page.locator('.review-amount')).toHaveText('R$ 9.007.199.254.740.993,01');
  const exactRequest = page.waitForRequest(r => r.url().endsWith('/api/transactions') && r.method() === 'POST');
  const exactResponse = await confirm(page, 'Confirmar depósito');
  expect((await exactRequest).postData()?.includes('"amount":9007199254740993.01')).toBe(true);
  expect((await exactResponse.text()).includes('9007199254740993.01')).toBe(true);
  await expect(page.locator('.receipt-amount')).toHaveText('R$ 9.007.199.254.740.993,01');
  await layouts(page, 'receipt', info);

  await page.route('**/api/notifications?*', route => route.fulfill({ status: 401, contentType: 'application/json', body: '{"code":"AUTH_INVALID_TOKEN","message":"Token expirado."}' }));
  await nav(page, 'Notificações');
  await expect(page).toHaveURL(/\/entrar$/);
  await expect(page.getByText(/Sua sessão expirou/)).toBeVisible();
  await page.unroute('**/api/notifications?*');
  expect(await page.evaluate(() => localStorage.length === 0 && sessionStorage.length === 0 && document.cookie === '')).toBe(true);
  await login(page, address);
  await page.reload();
  await expect(page).toHaveURL(/\/entrar/);
  expect(errors).toEqual([]);
});

test('cadastro acessível e responsivo', async ({ page }, info) => {
  await page.goto('/cadastro');
  await expect(page.locator('#register-name')).toBeVisible();
  await layouts(page, 'register', info);
  await expect(page.locator('html')).toHaveAttribute('lang', 'pt-BR');
  await expect(page.getByRole('heading', { level: 1 })).toHaveCount(1);
  await page.locator('#register-name').focus();
  await page.keyboard.press('Tab');
  await expect(page.locator('#register-email')).toBeFocused();
  await page.keyboard.press('Tab');
  await expect(page.locator('#register-password')).toBeFocused();
});
