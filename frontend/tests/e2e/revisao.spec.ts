import { expect, test, type Browser, type Page, type TestInfo } from '@playwright/test';
import { readFile } from 'node:fs/promises';
import { entrar, semRolagemHorizontal, verificarAcessibilidade } from './suporte';

// Escreve só na organização Boreal: o inventário da Aurora tem contagem fixa em outro teste.
const ANALISTA = 'analista@boreal.test';
const GESTOR = 'gestor@boreal.test';

// Em sequência, para não exceder o limite de logins simultâneos por conta.
test.describe.configure({ mode: 'default' });

async function outraPessoa(browser: Browser, info: TestInfo, email: string) {
  const contexto = await browser.newContext(info.project.use);
  const pagina = await contexto.newPage();
  await entrar(pagina, email);
  return pagina;
}

async function cadastrar(page: Page, nome: string) {
  await page.goto('/sistemas/novo');
  await page.getByLabel('Nome').fill(nome);
  await page.getByLabel('Ambiente').selectOption('Produção');
  await page.getByLabel('Criticidade').selectOption('Alta');
  await page.getByLabel('Descrição').fill('Dado sintético do E2E');
  await page.getByRole('button', { name: 'Cadastrar' }).click();
  await expect(page.getByRole('heading', { name: nome })).toBeVisible();
  return page.url();
}

/** Avalia o sistema aberto e devolve o endereço da avaliação concluída. */
async function avaliar(page: Page, respostas: [dc: string, valor: string][], restricao: string) {
  await page.getByRole('button', { name: 'Nova avaliação' }).click();
  await page.getByLabel('Versão do modelo').selectOption('WER-2025-v1');
  await page.getByRole('button', { name: 'Iniciar avaliação' }).click();
  for (const [dc, valor] of respostas) {
    await expect(page.getByRole('heading', { name: new RegExp(`^${dc} · `) })).toBeVisible();
    await page.getByRole('radio', { name: valor }).check();
    await page.getByRole('button', { name: 'Continuar' }).click();
  }
  await expect(page.getByRole('region', { name: /Caminho completo/ })).toBeVisible();
  await page.getByRole('radio', { name: restricao, exact: true }).check();
  if (restricao === 'Sim') await page.getByLabel('Qual é a restrição').fill('Contrato sintético');
  await page.getByRole('button', { name: 'Concluir avaliação' }).click();
  await page.getByRole('dialog').getByRole('button', { name: 'Concluir' }).click();
  await expect(page.getByRole('region', { name: 'Recomendação do modelo' })).toBeVisible();
  return page.url();
}

const revisao = (page: Page) => page.getByRole('region', { name: 'Revisão do gestor' });

async function registrar(page: Page, nome: string, campo: string, texto: string) {
  await page.getByRole('button', { name: `Registrar: ${nome}` }).click();
  await page.getByLabel(campo, { exact: true }).fill(texto);
  await page.getByRole('dialog').getByRole('button', { name: 'Registrar' }).click();
  await expect(page.getByRole('dialog')).toHaveCount(0);
}

test('RF12, RN06 e RN07: Retire só é aprovado com análise, plano e verificação', async ({
  page,
  browser,
}, info) => {
  test.slow(); // Várias análises do axe e um segundo navegador.
  const nome = `Revisado ${crypto.randomUUID().slice(0, 8)}`;
  await entrar(page, ANALISTA);
  await cadastrar(page, nome);
  const url = await avaliar(
    page,
    [
      ['DC5', 'Não'],
      ['DC7', 'Sim'],
      ['DC9', 'Não'],
    ],
    'Sim',
  );
  await expect(revisao(page)).toContainText('Bloqueada por pendência');
  await expect(page.getByRole('button', { name: 'Registrar revisão' })).toHaveCount(0);
  await verificarAcessibilidade(page);
  await semRolagemHorizontal(page);
  await page.screenshot({ path: info.outputPath('bloqueada-analista.png'), fullPage: true });

  const gestor = await outraPessoa(browser, info, GESTOR);
  await gestor.goto('/avaliacoes?situacao=AGUARDANDO_REVISAO');
  await gestor.getByRole('link', { name: nome }).click();
  await gestor.getByRole('button', { name: 'Registrar revisão' }).click();
  await verificarAcessibilidade(gestor);
  await gestor.getByRole('radio', { name: 'Confirmar Retire' }).check();
  await gestor.getByRole('dialog').getByRole('button', { name: 'Registrar revisão' }).click();
  await expect(gestor.getByRole('list', { name: 'Pré-requisitos pendentes' })).toContainText(
    /Análise da restrição.*Plano de desativação.*Verificação das dependências/,
  );
  await verificarAcessibilidade(gestor);
  await gestor.screenshot({ path: info.outputPath('recusa.png') });
  await gestor.keyboard.press('Escape');
  await expect(gestor.getByRole('button', { name: 'Registrar revisão' })).toBeFocused();
  await registrar(gestor, 'Análise da restrição', 'Parecer', 'Parecer sintético');
  await expect(revisao(gestor)).not.toContainText('análise da restrição');

  await page.reload();
  await registrar(page, 'Plano de desativação', 'Plano', 'Plano sintético');
  await page.getByRole('button', { name: 'Registrar: Verificação das dependências' }).click();
  await expect(page.getByRole('dialog')).toContainText('nenhum sistema do inventário dependia');
  await verificarAcessibilidade(page);
  await page.screenshot({ path: info.outputPath('verificacao.png') });
  await page.getByLabel('Resultado da verificação').fill('Sem dependentes');
  await page.getByRole('dialog').getByRole('button', { name: 'Registrar' }).click();
  await expect(revisao(page)).toContainText('Aguardando revisão');

  await gestor.reload();
  await gestor.getByRole('button', { name: 'Registrar revisão' }).click();
  await gestor.getByRole('radio', { name: 'Confirmar Retire' }).check();
  await gestor.getByRole('dialog').getByRole('button', { name: 'Registrar revisão' }).click();
  await expect(revisao(gestor)).toContainText('Confirmou Retire');
  await verificarAcessibilidade(gestor);
  await semRolagemHorizontal(gestor);
  await gestor.screenshot({ path: info.outputPath('confirmada.png'), fullPage: true });

  // D5: revisada no inventário, e o sistema continua lá.
  await gestor.goto('/sistemas');
  await gestor.getByLabel('Nome').fill(nome);
  await gestor.getByLabel('Avaliação').selectOption('Revisada');
  await gestor.getByRole('button', { name: 'Filtrar' }).click();
  await expect(gestor.getByRole('row', { name: nome })).toContainText('Revisada');

  // RF13: página, impressão e JSON.
  await gestor.goto(`${url}/relatorio`);
  await expect(gestor.getByRole('heading', { name: 'Relatório da avaliação' })).toBeVisible();
  await verificarAcessibilidade(gestor);
  await semRolagemHorizontal(gestor);
  await gestor.screenshot({ path: info.outputPath('relatorio.png'), fullPage: true });
  const espera = gestor.waitForEvent('download');
  await gestor.getByRole('button', { name: 'Baixar JSON' }).click();
  const baixado = JSON.parse(await readFile(await (await espera).path(), 'utf8')) as {
    aprovacao: { situacao: string };
  };
  expect(baixado.aprovacao.situacao).toBe('CONFIRMADA');
  await gestor.emulateMedia({ media: 'print' });
  await expect(gestor.getByRole('button', { name: 'Imprimir ou salvar em PDF' })).toBeHidden();
  await expect(gestor.getByRole('button', { name: 'Sair' })).toBeHidden();
  await expect(gestor.getByRole('navigation')).toHaveCount(0);
  await expect(revisao(gestor)).toBeVisible();
  await gestor.pdf({ path: info.outputPath('relatorio.pdf'), format: 'A4' });
  await gestor.context().close();
});

test('T11, T19 e RF11: divergência preserva o original, e as avaliações são comparáveis', async ({
  page,
  browser,
}, info) => {
  test.slow();
  const nome = `Comparado ${crypto.randomUUID().slice(0, 8)}`;
  await entrar(page, ANALISTA);
  const sistema = await cadastrar(page, nome);
  const primeira = await avaliar(
    page,
    [
      ['DC5', 'Sim'],
      ['DC2', 'Não'],
      ['DC12', 'Não'],
    ],
    'Não verificada',
  );
  await page.getByRole('link', { name: 'Comparar' }).click();
  await expect(page.getByText('Não há com o que comparar')).toBeVisible();
  await page.goto(sistema);
  const segunda = await avaliar(
    page,
    [
      ['DC5', 'Sim'],
      ['DC2', 'Não'],
      ['DC12', 'Sim'],
    ],
    'Não',
  );

  const gestor = await outraPessoa(browser, info, GESTOR);
  await gestor.goto(primeira);
  await expect(gestor.getByText('Isso não bloqueia a aprovação')).toBeVisible();
  await gestor.getByRole('button', { name: 'Registrar revisão' }).click();
  await gestor.getByRole('radio', { name: 'Divergir' }).check();
  await gestor.getByLabel('Estratégia aprovada').selectOption('Rehost');
  await gestor.getByLabel('Motivo').fill('Motivo sintético');
  await verificarAcessibilidade(gestor);
  await gestor.screenshot({ path: info.outputPath('divergir.png') });
  await gestor.getByRole('dialog').getByRole('button', { name: 'Registrar revisão' }).click();
  await expect(revisao(gestor)).toContainText('Divergiu e aprovou Rehost');
  await expect(gestor.getByRole('region', { name: 'Recomendação do modelo' })).toContainText(
    'Replatform',
  );
  await verificarAcessibilidade(gestor);
  await gestor.screenshot({ path: info.outputPath('divergente.png'), fullPage: true });
  await gestor.context().close();

  await page.goto(segunda);
  await page.getByRole('link', { name: 'Comparar' }).click();
  const linha = (item: string) => page.getByRole('row', { name: new RegExp(`^${item}`) });
  await expect(linha('Recomendação do modelo')).toContainText(/Diferente.*Repurchase.*Replatform/);
  await expect(linha('Estratégia aprovada')).toContainText(/Aguardando revisão.*Rehost/);
  await expect(linha('DC5')).toContainText('Igual');
  await expect(linha('DC12')).toContainText('Diferente');
  await verificarAcessibilidade(page);
  await semRolagemHorizontal(page);
  // A diferença precisa estar à vista também em 375 px, sem rolar a tabela.
  for (const tabela of await page.getByRole('region', { name: /^Comparação: / }).all()) {
    expect(await tabela.evaluate((e) => e.scrollWidth - e.clientWidth)).toBeLessThanOrEqual(0);
  }
  await page.screenshot({ path: info.outputPath('comparacao.png'), fullPage: true });
});
