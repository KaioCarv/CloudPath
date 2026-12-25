import { expect, test, type Page } from '@playwright/test';
import {
  aguardarEmail,
  entrar,
  extrairLink,
  semRolagemHorizontal,
  verificarAcessibilidade,
} from './suporte';

// Usa a organização Boreal: a lista da Aurora tem contagem fixa em outro teste.
const ADMIN = 'administrador@boreal.test';

// Em sequência: o limite de login conta tentativas em andamento, e seis entradas simultâneas com a
// mesma conta e origem excedem as cinco permitidas.
test.describe.configure({ mode: 'default' });

const novoEmail = () => `e2e-${crypto.randomUUID()}@boreal.test`;

test.beforeEach(({ page }) => {
  page.on('pageerror', (erro) => {
    throw erro;
  });
  page.on('console', (m) => {
    if (/Content Security Policy/i.test(m.text())) throw new Error(m.text());
  });
});

async function criarUsuario(page: Page, nome: string, email: string) {
  await page.goto('/usuarios/novo');
  await page.getByLabel('Nome').fill(nome);
  await page.getByLabel('E-mail').fill(email);
  await page.getByRole('checkbox', { name: 'Analista' }).check();
  await page.getByRole('button', { name: 'Criar e convidar' }).click();
  await expect(page.getByText('O convite foi enviado por e-mail')).toBeVisible();
}

async function definirSenha(page: Page, link: string, senha: string) {
  await page.goto(link);
  await page.getByLabel('Nova senha', { exact: true }).fill(senha);
  await page.getByLabel('Repita a nova senha').fill(senha);
  await page.getByRole('button', { name: 'Definir senha' }).click();
}

test('RF23: convite, primeira senha, edição e desativação', async ({ page, browser }, info) => {
  test.slow(); // Percorre dois navegadores e várias análises do axe.
  const email = novoEmail();
  await entrar(page, ADMIN);
  await page.goto('/usuarios');
  await page.getByRole('link', { name: 'Novo usuário' }).click();
  await verificarAcessibilidade(page);
  await semRolagemHorizontal(page);
  await page.screenshot({ path: info.outputPath('novo-usuario.png'), fullPage: true });
  await criarUsuario(page, 'Pessoa convidada', email);
  await expect(page.getByText('Convite pendente')).toBeVisible();
  await verificarAcessibilidade(page);
  await page.screenshot({ path: info.outputPath('convite-pendente.png'), fullPage: true });
  const detalhe = page.url();

  const outro = await browser.newContext();
  const pessoa = await outro.newPage();
  const link = extrairLink(await aguardarEmail(page, email, 'Seu acesso ao CloudPath'));
  await pessoa.goto(link);
  await verificarAcessibilidade(pessoa);
  await pessoa.screenshot({ path: info.outputPath('definir-senha.png'), fullPage: true });
  await definirSenha(pessoa, link, '1qaz2wsx3edc');
  await expect(pessoa.getByText('É muito comum. Escolha outra.')).toBeVisible();
  await definirSenha(pessoa, link, 'girafa azul no telhado');
  await expect(pessoa.getByText('Senha definida. Entre com a nova senha.')).toBeVisible();
  await verificarAcessibilidade(pessoa);
  await entrar(pessoa, email, 'girafa azul no telhado');
  await pessoa.goto('/conta');
  await expect(pessoa.getByRole('heading', { name: 'Minha conta' })).toBeVisible();

  await page.reload();
  await expect(page.getByText('Ativo', { exact: true })).toBeVisible();
  await page.getByRole('link', { name: 'Editar' }).click();
  await page.getByRole('checkbox', { name: 'Gestor' }).check();
  await verificarAcessibilidade(page);
  await page.getByRole('button', { name: 'Salvar' }).click();
  await expect(page.getByText('Alterações salvas.')).toBeVisible();
  expect(page.url()).toBe(detalhe);
  await pessoa.reload();
  await expect(pessoa.getByText('Gestor')).toBeVisible();

  const desativar = page.getByRole('button', { name: 'Desativar' });
  await desativar.focus();
  await page.keyboard.press('Enter');
  const dialogo = page.getByRole('dialog', { name: 'Desativar Pessoa convidada?' });
  await expect(dialogo).toBeVisible();
  await verificarAcessibilidade(page);
  await page.screenshot({ path: info.outputPath('desativar.png') });
  await page.keyboard.press('Escape');
  await expect(dialogo).toBeHidden();
  await expect(desativar).toBeFocused();
  await desativar.click();
  await dialogo.getByRole('button', { name: 'Desativar' }).click();
  await expect(page.getByText('Usuário desativado.')).toBeVisible();
  await pessoa.reload();
  await expect(pessoa.getByRole('heading', { name: 'Entrar' })).toBeVisible();
  await outro.close();
});

test('RF23: recuperar a senha encerra a sessão anterior, e o link só serve uma vez', async ({
  page,
}, info) => {
  test.slow();
  const email = novoEmail();
  await entrar(page, ADMIN);
  await criarUsuario(page, 'Pessoa esquecida', email);
  const convite = extrairLink(await aguardarEmail(page, email, 'Seu acesso ao CloudPath'));

  // No mesmo navegador: definir a senha encerra a sessão de quem convidou.
  await definirSenha(page, convite, 'primeira frase secreta');
  await expect(page.getByText('Senha definida.')).toBeVisible();

  await page.getByRole('link', { name: 'Esqueci minha senha' }).click();
  await verificarAcessibilidade(page);
  await page.getByLabel('E-mail').fill(email);
  await page.keyboard.press('Enter');
  await expect(page.getByText('Se houver uma conta ativa')).toBeVisible();
  await verificarAcessibilidade(page);
  await page.screenshot({ path: info.outputPath('recuperar-senha.png'), fullPage: true });

  const link = extrairLink(await aguardarEmail(page, email, 'Redefinição de senha'));
  await definirSenha(page, link, 'segunda frase secreta');
  await expect(page.getByText('Senha definida.')).toBeVisible();
  await definirSenha(page, link, 'terceira frase secreta');
  await expect(page.getByRole('alert')).toContainText('expirou ou já foi usado');
  await verificarAcessibilidade(page);
  await page.screenshot({ path: info.outputPath('link-invalido.png'), fullPage: true });

  await page.goto('/entrar');
  await page.getByLabel('E-mail').fill(email);
  await page.getByLabel('Senha').fill('primeira frase secreta');
  await page.keyboard.press('Enter');
  await expect(page.getByRole('alert')).toContainText('E-mail ou senha inválidos');
  await entrar(page, email, 'segunda frase secreta');
});

test('RF23: trocar a senha em Minha conta mantém esta sessão e encerra as outras', async ({
  page,
  browser,
}, info) => {
  test.slow();
  const email = novoEmail();
  await entrar(page, ADMIN);
  await criarUsuario(page, 'Pessoa que troca a senha', email);
  const convite = extrairLink(await aguardarEmail(page, email, 'Seu acesso ao CloudPath'));
  await definirSenha(page, convite, 'primeira frase secreta');
  await expect(page.getByText('Senha definida.')).toBeVisible();
  await entrar(page, email, 'primeira frase secreta');
  const outro = await browser.newContext();
  const outraAba = await outro.newPage();
  await entrar(outraAba, email, 'primeira frase secreta');

  await page.goto('/conta');
  const atual = page.getByLabel('Senha atual');
  const nova = page.getByLabel('Nova senha', { exact: true });
  const repetida = page.getByLabel('Repita a nova senha');
  await atual.fill('nao e esta');
  await nova.fill('segunda frase secreta');
  await repetida.fill('segunda frase secreta');
  await page.keyboard.press('Enter');
  await expect(atual).toHaveAccessibleDescription('Está incorreta.');
  await expect(atual).toBeFocused();
  await verificarAcessibilidade(page);
  await semRolagemHorizontal(page);
  await page.screenshot({ path: info.outputPath('alterar-senha-erro.png'), fullPage: true });

  // Só com o teclado, a partir do campo que recebeu o foco.
  await page.keyboard.press('ControlOrMeta+A');
  await page.keyboard.type('primeira frase secreta');
  await page.keyboard.press('Enter');
  await expect(page.getByRole('status')).toContainText('Senha alterada.');
  await expect(atual).toHaveValue('');
  await verificarAcessibilidade(page);
  await page.screenshot({ path: info.outputPath('alterar-senha.png'), fullPage: true });
  await aguardarEmail(page, email, 'Sua senha do CloudPath foi alterada');

  await page.reload();
  await expect(page.getByRole('heading', { name: 'Minha conta' })).toBeVisible();
  await outraAba.reload();
  await expect(outraAba.getByRole('heading', { name: 'Entrar' })).toBeVisible();
  await entrar(outraAba, email, 'segunda frase secreta');
  await outro.close();
});

test('RF23: a organização não fica sem administrador', async ({ page }) => {
  await entrar(page, ADMIN);
  // Pelo endereço, porque na lista a pessoa pode estar em qualquer página.
  const { id } = (await (await page.request.get('/api/auth/me')).json()) as { id: string };
  await page.goto(`/usuarios/${id}`);
  await page.getByRole('button', { name: 'Desativar' }).click();
  await page.getByRole('dialog').getByRole('button', { name: 'Desativar' }).click();
  await expect(page.getByRole('dialog').getByRole('alert')).toContainText(
    'ao menos um administrador ativo',
  );
});
