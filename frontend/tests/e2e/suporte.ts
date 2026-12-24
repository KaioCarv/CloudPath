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
export const ID_CADASTRO_AURORA = '00000001-0000-4000-8000-000000000101';

export async function entrar(page: Page, email: string, senha = SENHA) {
  await page.goto('/entrar');
  await page.getByLabel('E-mail').fill(email);
  await page.getByLabel('Senha').fill(senha);
  await page.getByRole('button', { name: 'Entrar' }).click();
  // Logins simultâneos logo após a subida da API levaram até 4,6 s; depois, menos de 1 s.
  await expect(page.getByRole('button', { name: 'Sair' })).toBeVisible({ timeout: 15_000 });
}

export async function verificarAcessibilidade(page: Page) {
  // No meio de uma transição de cor, o axe mediria um contraste que ninguém chega a ler. As animações
  // sem fim, como a de carregamento, não são aguardadas.
  await page.evaluate(() =>
    Promise.allSettled(
      document
        .getAnimations()
        .filter((a) => a.effect?.getComputedTiming().endTime !== Infinity)
        .map((a) => a.finished),
    ),
  );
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

const CAIXA = process.env.CLOUDPATH_EMAIL_URL ?? 'http://localhost:8025';

/** Texto da mensagem mais recente recebida pelo endereço no Mailpit do Compose. */
export async function aguardarEmail(page: Page, para: string, assunto: string): Promise<string> {
  let id: string | undefined;
  await expect(async () => {
    const busca = await page.request.get(`${CAIXA}/api/v1/search`, {
      params: { query: `to:"${para}" subject:"${assunto}"` },
    });
    id = ((await busca.json()) as { messages: { ID: string }[] }).messages[0]?.ID;
    expect(id).toBeDefined();
  }).toPass({ timeout: 10_000 });
  const mensagem = await page.request.get(`${CAIXA}/api/v1/message/${id}`);
  return ((await mensagem.json()) as { Text: string }).Text;
}

export function extrairLink(texto: string): string {
  const link = /https?:\/\/\S+\/definir-senha#\S+/.exec(texto)?.[0];
  if (!link) throw new Error('Mensagem sem link');
  return link;
}
