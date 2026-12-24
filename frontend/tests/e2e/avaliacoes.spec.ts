import { expect, test, type Page } from '@playwright/test';
import { entrar, semRolagemHorizontal, verificarAcessibilidade } from './suporte';

// Escreve só na organização Boreal: o inventário da Aurora tem contagem fixa em outro teste.
const ANALISTA = 'analista@boreal.test';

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

async function iniciar(page: Page, nome: string) {
  await page.goto('/sistemas/novo');
  await page.getByLabel('Nome').fill(nome);
  await page.getByLabel('Ambiente').selectOption('Produção');
  await page.getByLabel('Criticidade').selectOption('Alta');
  await page.getByLabel('Descrição').fill('Dado sintético do E2E');
  await page.getByRole('button', { name: 'Cadastrar' }).click();
  await expect(page.getByText('Este sistema ainda não foi avaliado.')).toBeVisible();
  await page.getByRole('button', { name: 'Nova avaliação' }).click();
  await page.getByLabel('Versão do modelo').selectOption('WER-2025-v1');
}

const pergunta = (page: Page, dc: string) =>
  page.getByRole('heading', { name: new RegExp(`^${dc} · `) });

async function responder(page: Page, dc: string, valor: string) {
  await expect(pergunta(page, dc)).toBeVisible();
  await page.getByRole('radio', { name: valor }).check();
  await page.getByRole('button', { name: 'Continuar' }).click();
}

/** Em telas pequenas o caminho começa recolhido. */
async function abrirCaminho(page: Page) {
  const mostrar = page.getByRole('button', { name: 'Mostrar' });
  if (await mostrar.isVisible()) await mostrar.click();
}

test('RF06 a RF08, RF10, T08 e T09: do rascunho à recomendação', async ({
  page,
  browser,
}, info) => {
  test.slow(); // Várias análises do axe e um segundo navegador.
  const nome = `Avaliado ${crypto.randomUUID().slice(0, 8)}`;
  await entrar(page, ANALISTA);
  await iniciar(page, nome);
  await verificarAcessibilidade(page);
  await page.screenshot({ path: info.outputPath('nova.png') });
  await page.getByRole('button', { name: 'Iniciar avaliação' }).click();
  await expect(page.getByRole('heading', { name: `Avaliação de ${nome}` })).toBeVisible();
  const url = page.url();
  await verificarAcessibilidade(page);
  await semRolagemHorizontal(page);
  await page.screenshot({ path: info.outputPath('questionario.png'), fullPage: true });

  // T08: desconhecido fica pendente.
  await page.getByLabel('Justificativa').fill('Falta consultar a equipe');
  await responder(page, 'DC5', 'Desconhecido');
  await expect(page.getByText('DC5 está como “Desconhecido”')).toBeVisible();
  await expect(page.getByRole('button', { name: 'Concluir avaliação' })).toHaveCount(0);
  await verificarAcessibilidade(page);
  await page.screenshot({ path: info.outputPath('pendente.png'), fullPage: true });

  await responder(page, 'DC5', 'Sim');
  await expect(pergunta(page, 'DC2')).toBeFocused();
  await page.getByLabel('Evidência').fill('Diagrama sintético');
  await page.getByRole('radio', { name: 'Não' }).check();
  await page.getByRole('button', { name: 'Salvar e sair' }).click();
  await expect(page).toHaveURL('/avaliacoes');
  await verificarAcessibilidade(page);
  await semRolagemHorizontal(page);
  await page.screenshot({ path: info.outputPath('lista.png'), fullPage: true });

  // Retomada do rascunho no ponto em que parou.
  await page.getByRole('link', { name: nome }).click();
  await expect(pergunta(page, 'DC12')).toBeVisible();

  // T09: mudar DC5 invalida DC2.
  await abrirCaminho(page);
  await page.getByRole('button', { name: 'Alterar DC5' }).click();
  await expect(pergunta(page, 'DC5')).toBeFocused();
  await expect(page.getByLabel('Justificativa')).toHaveValue('Falta consultar a equipe');
  await page.getByRole('radio', { name: 'Não' }).check();
  await expect(page.getByText('A resposta a DC2 deixará de valer')).toBeVisible();
  await verificarAcessibilidade(page);
  await page.screenshot({ path: info.outputPath('alterar.png'), fullPage: true });
  await page.getByRole('button', { name: 'Salvar alteração' }).click();
  await expect(pergunta(page, 'DC7')).toBeFocused();
  await abrirCaminho(page);
  await page.getByRole('button', { name: 'Alterar DC5' }).click();
  await page.getByRole('radio', { name: 'Sim' }).check();
  await page.getByRole('button', { name: 'Salvar alteração' }).click();
  await expect(page.getByText('a resposta aqui era “Não”')).toBeVisible();
  await expect(page.getByRole('radio', { name: 'Não' })).not.toBeChecked();
  await expect(page.getByLabel('Evidência')).toHaveValue('Diagrama sintético');
  await verificarAcessibilidade(page);
  await page.screenshot({ path: info.outputPath('conferir.png'), fullPage: true });
  await responder(page, 'DC2', 'Não');
  await responder(page, 'DC12', 'Não');

  const previa = page.getByRole('region', { name: /Caminho completo/ });
  await expect(previa).toContainText('Replatform');
  await expect(previa.getByRole('heading')).toBeFocused();
  await verificarAcessibilidade(page);
  await semRolagemHorizontal(page);
  await page.screenshot({ path: info.outputPath('completo.png'), fullPage: true });
  await page.getByRole('radio', { name: 'Sim' }).check();
  await page.getByRole('button', { name: 'Concluir avaliação' }).click();
  await expect(page.getByLabel('Qual é a restrição')).toBeFocused();
  await verificarAcessibilidade(page);
  await page.screenshot({ path: info.outputPath('restricao.png'), fullPage: true });
  await page.getByRole('radio', { name: 'Não', exact: true }).check();
  await page.getByRole('button', { name: 'Concluir avaliação' }).click();
  await verificarAcessibilidade(page);
  await page.screenshot({ path: info.outputPath('confirmar.png') });
  await page.getByRole('dialog').getByRole('button', { name: 'Concluir' }).click();
  const recomendacao = page.getByRole('region', { name: 'Recomendação do modelo' });
  await expect(recomendacao).toContainText(
    'No modelo WER-2025-v1, as respostas DC5 = Sim, DC2 = Não, DC12 = Não levam a Replatform.',
  );
  await expect(page.getByRole('radio')).toHaveCount(0);
  await verificarAcessibilidade(page);
  await semRolagemHorizontal(page);
  await page.screenshot({ path: info.outputPath('concluida.png'), fullPage: true });

  // D5: a situação aparece no inventário e no filtro.
  await page.goto('/sistemas');
  await page.getByLabel('Nome').fill(nome);
  await page.getByLabel('Avaliação').selectOption('Aguardando revisão');
  await page.getByRole('button', { name: 'Filtrar' }).click();
  await expect(page.getByRole('row', { name: nome })).toContainText('Aguardando revisão');

  // D4: outro perfil da organização consulta sem alterar.
  const outro = await browser.newContext(info.project.use);
  const leitura = await outro.newPage();
  await entrar(leitura, 'administrador@boreal.test');
  await leitura.goto(url);
  await expect(leitura.getByRole('region', { name: 'Recomendação do modelo' })).toBeVisible();
  await leitura.goto(new URL('/avaliacoes', url).href);
  await expect(leitura.getByRole('link', { name: nome })).toBeVisible();
  await outro.close();
});

test('RNF07: questionário pelo teclado, com rascunho somente leitura para os demais', async ({
  page,
  browser,
}, info) => {
  test.slow();
  const nome = `Teclado ${crypto.randomUUID().slice(0, 8)}`;
  await entrar(page, ANALISTA);
  await iniciar(page, nome);
  await page.getByRole('button', { name: 'Iniciar avaliação' }).press('Enter');
  await expect(pergunta(page, 'DC5')).toBeVisible();
  await page.getByRole('radio', { name: 'Sim' }).focus();
  await page.keyboard.press('ArrowDown'); // Escolhe "Não".
  await page.keyboard.press('Enter');
  await expect(pergunta(page, 'DC7')).toBeFocused();

  const outro = await browser.newContext(info.project.use);
  const leitura = await outro.newPage();
  await entrar(leitura, 'administrador@boreal.test');
  await leitura.goto(page.url());
  await expect(leitura.getByText('Critério pendente: DC7')).toBeVisible();
  await expect(leitura.getByRole('radio')).toHaveCount(0);
  await verificarAcessibilidade(leitura);
  await leitura.screenshot({ path: info.outputPath('leitura.png'), fullPage: true });
  await outro.close();
});

test('T10: avaliação inexistente ou de outra organização não é revelada', async ({ page }) => {
  await entrar(page, ANALISTA);
  await page.goto('/avaliacoes/00000000-0000-4000-8000-00000000dead');
  await expect(page.getByText('Avaliação não encontrada')).toBeVisible();
  await verificarAcessibilidade(page);
});
