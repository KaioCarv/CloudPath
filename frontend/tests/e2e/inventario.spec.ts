import { expect, test, type Page } from '@playwright/test';
import {
  entrar,
  ID_CADASTRO_AURORA,
  semRolagemHorizontal,
  verificarAcessibilidade,
} from './suporte';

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

async function cadastrar(page: Page, nome: string) {
  await page.goto('/sistemas/novo');
  await page.getByLabel('Nome').fill(nome);
  await page.getByLabel('Ambiente').selectOption('Produção');
  await page.getByLabel('Criticidade').selectOption('Crítica');
  await page.getByLabel('Descrição').fill('Dado sintético do E2E');
  await page.getByRole('button', { name: 'Cadastrar' }).click();
  await expect(page.getByText('Sistema cadastrado.')).toBeVisible();
  return page.url();
}

test('RF02 a RF05: cadastro, tecnologia, dependência, busca e exclusão', async ({ page }, info) => {
  test.slow(); // Várias análises do axe.
  const sufixo = crypto.randomUUID().slice(0, 8);
  const destino = `Integração ${sufixo}`;
  const origem = `Folha ${sufixo}`;

  await entrar(page, ANALISTA);
  await expect(page).toHaveURL('/sistemas');
  await page.getByRole('link', { name: 'Novo sistema' }).click();
  await verificarAcessibilidade(page);
  await semRolagemHorizontal(page);
  await page.screenshot({ path: info.outputPath('novo-sistema.png'), fullPage: true });
  const urlDestino = await cadastrar(page, destino);
  const urlOrigem = await cadastrar(page, origem);

  await page.getByRole('button', { name: 'Adicionar tecnologia' }).click();
  const dialogo = page.getByRole('dialog');
  await expect(dialogo.getByLabel('Nome')).toBeFocused();
  await verificarAcessibilidade(page);
  await page.screenshot({ path: info.outputPath('tecnologia.png') });
  await dialogo.getByLabel('Nome').fill('COBOL');
  await dialogo.getByLabel('Tipo').fill('Linguagem');
  await dialogo.getByLabel('Versão').fill('85');
  await dialogo.getByLabel('Evidência').fill('Manual técnico, p. 12');
  await dialogo.getByRole('button', { name: 'Salvar' }).click();
  await expect(page.getByRole('cell', { name: 'COBOL', exact: true })).toBeVisible();

  await page.getByRole('button', { name: 'Adicionar dependência' }).click();
  await dialogo.getByLabel('Buscar sistema').fill(`INTEGRACAO ${sufixo}`);
  await expect(dialogo.getByLabel('Sistema de destino').getByRole('option')).toHaveCount(2);
  await dialogo.getByLabel('Sistema de destino').selectOption(destino);
  await dialogo.getByLabel('Tipo').fill('API');
  await dialogo.getByLabel('Descrição').fill('Consulta diária');
  await dialogo.getByLabel('Criticidade').selectOption('Alta');
  await verificarAcessibilidade(page);
  await page.screenshot({ path: info.outputPath('dependencia.png') });
  await dialogo.getByRole('button', { name: 'Salvar' }).click();
  await expect(page.getByRole('link', { name: destino })).toBeVisible();
  await verificarAcessibilidade(page);
  await semRolagemHorizontal(page);
  await page.screenshot({ path: info.outputPath('sistema.png'), fullPage: true });

  // O destino está em uso: a exclusão é recusada até a dependência sair.
  await page.goto(urlDestino);
  await expect(page.getByRole('link', { name: origem })).toBeVisible();
  await page.getByRole('button', { name: 'Excluir' }).click();
  await dialogo.getByRole('button', { name: 'Excluir' }).click();
  await expect(dialogo.getByRole('alert')).toContainText('Outros sistemas dependem deste');
  await expect(dialogo.getByRole('link', { name: origem })).toBeVisible();
  await verificarAcessibilidade(page);
  await page.screenshot({ path: info.outputPath('em-uso.png') });

  await dialogo.getByRole('link', { name: origem }).click();
  await expect(page).toHaveURL(urlOrigem);
  await expect(dialogo).toHaveCount(0);
  await page.getByRole('button', { name: `Remover dependência de ${destino}` }).click();
  await dialogo.getByRole('button', { name: 'Remover' }).click();
  await expect(page.getByText('Nenhuma dependência registrada.')).toBeVisible();
  await expect(page.getByRole('heading', { name: 'Dependências', exact: true })).toBeFocused();

  await page.getByRole('link', { name: 'Editar', exact: true }).click();
  await page.getByLabel('Arquitetura').fill('Processamento em lote');
  await page.getByRole('button', { name: 'Salvar' }).click();
  await expect(page.getByText('Alterações salvas.')).toBeVisible();
  await expect(page.getByText('Processamento em lote')).toBeVisible();

  await page.goto(urlDestino);
  await page.getByRole('button', { name: 'Excluir' }).click();
  await dialogo.getByRole('button', { name: 'Excluir' }).click();
  await expect(page.getByText(`${destino} foi excluído do inventário.`)).toBeVisible();

  await page.getByLabel('Nome').fill(sufixo);
  await page.keyboard.press('Enter');
  await expect(page).toHaveURL(`/sistemas?nome=${sufixo}`);
  await expect(page.getByRole('row')).toHaveCount(2);
  await expect(page.getByRole('link', { name: origem })).toBeVisible();
  await page.getByLabel('Avaliação').selectOption('Revisada');
  await page.getByRole('button', { name: 'Filtrar' }).click();
  await expect(page.getByText('Nenhum sistema corresponde aos filtros')).toBeVisible();
  await verificarAcessibilidade(page);
  await page.goBack();
  await expect(page.getByRole('link', { name: origem })).toBeVisible();
  await expect(page.getByLabel('Avaliação')).toHaveValue('');
});

test('T10: sistema de outra organização aparece como inexistente', async ({ page }) => {
  await entrar(page, ANALISTA);
  await expect(page.getByRole('link', { name: 'Controle de Estoque (fictício)' })).toBeVisible();
  await expect(page.getByText('Portal de Matrículas')).toHaveCount(0);
  await page.goto(`/sistemas/${ID_CADASTRO_AURORA}`);
  await expect(page.getByText('Sistema não encontrado')).toBeVisible();
  await verificarAcessibilidade(page);
});

test('RF01: gestor consulta o inventário sem ações de escrita', async ({ page }, info) => {
  await entrar(page, 'gestor@aurora.test');
  await expect(page.getByRole('row')).toHaveCount(4);
  await verificarAcessibilidade(page);
  await semRolagemHorizontal(page);
  await page.screenshot({ path: info.outputPath('inventario.png'), fullPage: true });
  await page.getByRole('link', { name: 'Portal de Matrículas (fictício)' }).click();
  await expect(page.getByRole('cell', { name: 'WildFly' })).toBeVisible();
  await expect(page.getByRole('row', { name: /Serviço de pagamentos/ })).toContainText('Externo');
  await expect(page.getByRole('button', { name: /Adicionar|Editar|Remover|Excluir/ })).toHaveCount(
    0,
  );
  await verificarAcessibilidade(page);
  await page.screenshot({ path: info.outputPath('consulta.png'), fullPage: true });
});

test('RNF07: diálogo por teclado fecha com Esc e devolve o foco', async ({ page }) => {
  await entrar(page, ANALISTA);
  await page.getByRole('link', { name: 'Controle de Estoque (fictício)' }).click();
  for (const nome of ['Adicionar tecnologia', 'Adicionar dependência', 'Excluir']) {
    const botao = page.getByRole('button', { name: nome });
    await botao.focus();
    await page.keyboard.press('Enter');
    await expect(page.getByRole('dialog')).toBeVisible();
    await page.keyboard.press('Escape');
    await expect(page.getByRole('dialog')).toHaveCount(0);
    await expect(botao).toBeFocused();
  }
});
