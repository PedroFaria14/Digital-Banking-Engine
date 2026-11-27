import { randomUUID } from 'node:crypto';
import path from 'node:path';
import { expect, Page, TestInfo } from '@playwright/test';

export const password = 'educational test password 123!';
export const email = (name: string) => `${name.toLowerCase().replace(/[^a-z0-9]/g, '-')}-${randomUUID()}@example.com`;
export async function nav(page: Page, name: string) {
  await page.getByRole('navigation', { name: 'Navegação principal' }).getByRole('link', { name, exact: true }).click();
}
export async function login(page: Page, address: string) {
  await page.locator('#login-email').fill(address);
  await page.locator('#login-password').fill(password);
  const response = page.waitForResponse(r => r.url().endsWith('/api/auth/login') && r.status() === 200);
  await page.getByRole('button', { name: 'Entrar na minha conta', exact: true }).click();
  const token = (await (await response).json()).accessToken as string;
  await expect(page).toHaveURL(/\/inicio$/);
  await expect(page.getByRole('heading', { name: 'Sua visão geral', exact: true })).toBeVisible();
  return token;
}
export async function register(page: Page, name: string, address: string) {
  await page.goto('/cadastro');
  await page.locator('#register-name').fill(name);
  await page.locator('#register-email').fill(address);
  await page.locator('#register-password').fill(password);
  await page.locator('#register-confirmation').fill(password);
  await page.getByRole('button', { name: 'Criar meu acesso', exact: true }).click();
  await expect(page).toHaveURL(/\/entrar\?cadastro=ok$/);
  return login(page, address);
}
export async function createAccount(page: Page) {
  await nav(page, 'Minhas contas');
  await page.getByRole('button', { name: 'Nova conta', exact: true }).click();
  const response = page.waitForResponse(r => r.url().endsWith('/api/accounts') && r.request().method() === 'POST' && r.status() === 201);
  await page.getByRole('button', { name: 'Confirmar criação', exact: true }).click();
  const account = await (await response).json() as { id: number; number: string };
  await expect(page.getByRole('article', { name: `Conta ${account.number}`, exact: true })).toBeVisible();
  return account;
}
export async function review(page: Page, type: string, amount: string, destination?: number) {
  await page.locator('#operation-type').selectOption(type);
  if (destination !== undefined) await page.locator('#operation-destination').fill(String(destination));
  await page.locator('#operation-amount').fill(amount);
  await page.getByRole('button', { name: 'Revisar operação', exact: true }).click();
  await expect(page.getByRole('heading', { name: 'Confira os dados da operação', exact: true })).toBeVisible();
}
export async function confirm(page: Page, name: string) {
  const response = page.waitForResponse(r => r.url().endsWith('/api/transactions') && r.request().method() === 'POST' && r.status() === 201);
  await page.getByRole('button', { name, exact: true }).click();
  const result = await response;
  await expect(page.getByRole('heading', { name: 'Tudo certo por aqui.', exact: true })).toBeVisible();
  return result;
}
export async function layouts(page: Page, screen: string, info: TestInfo) {
  for (const width of [390, 768, 1440]) {
    await page.setViewportSize({ width, height: 1000 });
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth)).toBe(true);
    const name = `${screen}-${width}.png`;
    await page.screenshot({ path: info.outputPath(name), fullPage: true });
    const evidence = process.env['E2E_EVIDENCE_DIR'];
    if (evidence && [390, 1440].includes(width)) {
      await page.screenshot({ path: path.join(evidence, name), fullPage: true });
    }
  }
}
