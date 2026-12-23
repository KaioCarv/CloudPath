import AxeBuilder from '@axe-core/playwright';
import { expect, type Page } from '@playwright/test';
import { readFileSync } from 'node:fs';

/** Senha das contas sintéticas: variável de ambiente ou .env da raiz. */
function lerSenha(): string {
  if (process.env.CLOUDPATH_SEED_SENHA) return process.env.CLOUDPATH_SEED_SENHA;
  const env = readFileSync(new URL('../../../.env', import.meta.url), 'utf8');
  const senha = /^CLOUDPATH_SEED_SENHA=(.+)$/m.exec(env)?.[1]?.trim();
  if (!senha) throw new Error('Defina CLOUDPATH_SEED_SENHA no .env');
  return senha;
}

export const SENHA = lerSenha();

/** IDs fixos da semente de desenvolvimento. */
export const ID_ANALISTA_BOREAL = '00000002-0000-4000-8000-000000000002';

export async function entrar(page: Page, email: string) {
  await page.goto('/entrar');
  await page.getByLabel('E-mail').fill(email);
  await page.getByLabel('Senha').fill(SENHA);
  await page.getByRole('button', { name: 'Entrar' }).click();
  await expect(page.getByRole('button', { name: 'Sair' })).toBeVisible();
}

export async function verificarAcessibilidade(page: Page) {
  const { violations } = await new AxeBuilder({ page })
    .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa', 'best-practice'])
    .analyze();
  expect(violations.map((v) => `${v.id}: ${v.nodes.map((n) => n.target).join(', ')}`)).toEqual([]);
}

export async function semRolagemHorizontal(page: Page) {
  const sobra = await page.evaluate(
    () => document.documentElement.scrollWidth - document.documentElement.clientWidth,
  );
  expect(sobra).toBeLessThanOrEqual(0);
}
