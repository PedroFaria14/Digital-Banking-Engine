import { test, expect } from '@playwright/test';
import { createAccount, email, nav, register } from './helpers';

test('histórico mantém detalhes, formulário e extrato na conta indicada pela rota', async ({ page }) => {
  await register(page, 'Cliente Navegação', email('navigation'));
  const first = await createAccount(page);
  const second = await createAccount(page);
  const card = (number: string) => page.getByRole('article', { name: `Conta ${number}`, exact: true });

  await card(first.number).getByRole('link', { name: 'Detalhes', exact: true }).click();
  await expect(page.locator('.balance-label')).toHaveText(`Saldo da conta ${first.number}`);
  await nav(page, 'Minhas contas');
  await card(second.number).getByRole('link', { name: 'Detalhes', exact: true }).click();
  await expect(page.locator('.balance-label')).toHaveText(`Saldo da conta ${second.number}`);
  await page.evaluate(() => history.go(-2));
  await expect(page).toHaveURL(new RegExp(`/contas/${first.id}$`));
  await expect(page.locator('.balance-label')).toHaveText(`Saldo da conta ${first.number}`);
  await expect(page.getByRole('link', { name: 'Movimentar esta conta', exact: true }))
    .toHaveAttribute('href', `/operacoes?conta=${first.id}`);

  await page.getByRole('link', { name: 'Movimentar esta conta', exact: true }).click();
  await expect(page.locator('#account-picker')).toHaveValue(String(first.id));
  await nav(page, 'Minhas contas');
  await card(second.number).getByRole('link', { name: 'Movimentar', exact: true }).click();
  await expect(page.locator('#account-picker')).toHaveValue(String(second.id));
  await page.evaluate(() => history.go(-2));
  await expect(page).toHaveURL(new RegExp(`/operacoes\\?conta=${first.id}$`));
  await expect(page.locator('#account-picker')).toHaveValue(String(first.id));

  await nav(page, 'Minhas contas');
  await card(first.number).getByRole('link', { name: 'Detalhes', exact: true }).click();
  await page.getByRole('link', { name: 'Extrato completo', exact: true }).click();
  await expect(page.locator('#account-picker')).toHaveValue(String(first.id));
  await nav(page, 'Minhas contas');
  await card(second.number).getByRole('link', { name: 'Detalhes', exact: true }).click();
  await page.getByRole('link', { name: 'Extrato completo', exact: true }).click();
  await expect(page.locator('#account-picker')).toHaveValue(String(second.id));
  await page.evaluate(() => history.go(-3));
  await expect(page).toHaveURL(new RegExp(`/extrato\\?conta=${first.id}$`));
  await expect(page.locator('#account-picker')).toHaveValue(String(first.id));
});
