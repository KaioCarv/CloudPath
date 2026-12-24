import { expect, test } from '@playwright/test';
import { entrar, semRolagemHorizontal, verificarAcessibilidade } from './suporte';

const ID_WER = '00000000-0000-4000-8000-202500000001';

// Em sequência, para não exceder o limite de logins simultâneos por conta.
test.describe.configure({ mode: 'default' });

test.beforeEach(({ page }) => {
  page.on('pageerror', (erro) => {
    throw erro;
  });
  page.on('console', (m) => {
    if (/Content Security Policy/i.test(m.text())) throw new Error(m.text());
  });
});

test('RF14: gestor consulta o modelo de referência sem ações de escrita', async ({
  page,
}, info) => {
  await entrar(page, 'gestor@aurora.test');
  await page.goto('/modelos');
  await verificarAcessibilidade(page);
  await page.getByRole('link', { name: 'WER-2025-v1' }).click();
  await expect(page).toHaveURL(`/modelos/${ID_WER}`);
  // Doze critérios e o cabeçalho; DC6 conforme o ADR 0001.
  await expect(page.getByRole('row')).toHaveCount(13);
  await expect(page.getByRole('row').nth(1)).toContainText('DC5 Arquitetura moderna Início');
  await expect(page.getByRole('row', { name: /^DC6 / }).getByRole('cell')).toHaveText([
    /Escalabilidade .*alta complexidade de escalabilidade/,
    'Rearchitect',
    'Refactor',
  ]);
  await expect(page.getByRole('button', { name: /Validar|Publicar/ })).toHaveCount(0);
  await expect(page.getByRole('link', { name: /Editar|Criar versão/ })).toHaveCount(0);
  await verificarAcessibilidade(page);
  await semRolagemHorizontal(page);
  await page.screenshot({ path: info.outputPath('modelo.png'), fullPage: true });
});

test('RF14 e T12: cria, recusa a árvore com ciclo, corrige e publica', async ({
  page,
  browser,
}, info) => {
  test.slow(); // Várias análises do axe e um segundo navegador.
  const identificador = `E2E-${crypto.randomUUID().slice(0, 8)}`;
  await entrar(page, 'administrador@aurora.test');
  await page.goto(`/modelos/${ID_WER}`);
  await page.getByRole('link', { name: 'Criar versão a partir desta' }).click();
  await expect(page.getByLabel('Modelo de base')).toHaveValue(ID_WER);
  await verificarAcessibilidade(page);
  await semRolagemHorizontal(page);
  await page.getByLabel('Identificador').fill(identificador);
  await page.getByLabel('Descrição').fill('Dado sintético do E2E');
  await page.getByRole('button', { name: 'Criar rascunho' }).click();
  await expect(page.getByText('Rascunho criado')).toBeVisible();
  const url = page.url();
  await expect(page.getByRole('row')).toHaveCount(13);

  await page.getByRole('link', { name: 'Editar' }).click();
  const dc6 = page.getByRole('group', { name: 'DC6', exact: true });
  await dc6.getByLabel('Se sim').selectOption('DC5 · Arquitetura moderna');
  await verificarAcessibilidade(page);
  await semRolagemHorizontal(page);
  await page.screenshot({ path: info.outputPath('editor.png'), fullPage: true });
  await page.getByRole('button', { name: 'Salvar rascunho' }).click();
  await expect(page.getByText('Alterações salvas.')).toBeVisible();

  await page.getByRole('button', { name: 'Validar' }).click();
  const problemas = page.getByRole('list', { name: 'Problemas da árvore' });
  await expect(problemas).toContainText('volta ao ponto de partida');
  await verificarAcessibilidade(page);
  await page.getByRole('button', { name: 'Publicar' }).click();
  const dialogo = page.getByRole('dialog');
  await dialogo.getByRole('button', { name: 'Publicar' }).click();
  await expect(dialogo.getByRole('alert')).toContainText('volta ao ponto de partida');
  await verificarAcessibilidade(page);
  await page.screenshot({ path: info.outputPath('recusa.png') });
  await page.keyboard.press('Escape');
  await expect(page.getByRole('button', { name: 'Publicar' })).toBeFocused();

  await page.getByRole('link', { name: 'Editar' }).click();
  await dc6.getByLabel('Se sim').selectOption('Rearchitect');
  await page.getByRole('button', { name: 'Adicionar critério' }).click();
  const dc13 = page.getByRole('group', { name: 'DC13', exact: true });
  await expect(dc13.getByLabel('Dimensão')).toBeFocused();
  await dc13.getByLabel('Dimensão').fill('Dimensão sintética');
  await dc13.getByLabel('Pergunta').fill('Pergunta sintética?');
  await dc13.getByLabel('Se sim').selectOption('Retain');
  await dc13.getByLabel('Se não').selectOption('Retire');
  await page
    .getByRole('group', { name: 'DC10', exact: true })
    .getByLabel('Se não')
    .selectOption('DC13 · Dimensão sintética');
  await page.getByRole('button', { name: 'Salvar rascunho' }).click();
  await expect(page.getByRole('row')).toHaveCount(14);

  // Enquanto é rascunho, só o administrador o encontra.
  const outro = await browser.newContext();
  const analista = await outro.newPage();
  await entrar(analista, 'analista@aurora.test');
  await analista.goto(url);
  await expect(analista.getByText('Modelo não encontrado')).toBeVisible();

  await page.getByRole('button', { name: 'Validar' }).click();
  await expect(page.getByText('pode ser publicada')).toBeVisible();
  await page.getByRole('button', { name: 'Publicar' }).click();
  await dialogo.getByRole('button', { name: 'Publicar' }).click();
  await expect(page.getByText('Modelo publicado. A partir de agora')).toBeVisible();
  await expect(page.getByRole('button', { name: 'Publicar' })).toHaveCount(0);
  await verificarAcessibilidade(page);
  await page.screenshot({ path: info.outputPath('publicado.png'), fullPage: true });
  await page.goto(`${url}/editar`);
  await expect(page.getByText('Modelo publicado não pode ser alterado')).toBeVisible();

  await analista.reload();
  await expect(analista.getByRole('row')).toHaveCount(14);
  await outro.close();
});

test('T10: modelo da Aurora não existe para a Boreal', async ({ page, browser }) => {
  const identificador = `E2E-${crypto.randomUUID().slice(0, 8)}`;
  await entrar(page, 'administrador@aurora.test');
  await page.goto('/modelos/novo');
  await page.getByLabel('Modelo de base').selectOption('WER-2025-v1');
  await page.getByLabel('Identificador').fill(identificador);
  await page.getByLabel('Descrição').fill('Dado sintético do E2E');
  await page.getByRole('button', { name: 'Criar rascunho' }).click();
  await expect(page.getByText('Rascunho criado')).toBeVisible();

  const outro = await browser.newContext();
  const boreal = await outro.newPage();
  await entrar(boreal, 'analista@boreal.test');
  await boreal.goto(page.url());
  await expect(boreal.getByText('Modelo não encontrado')).toBeVisible();
  await outro.close();
});
