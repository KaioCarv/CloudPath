import { expect, test } from '@playwright/test';
import {
  entrar,
  ID_ANALISTA_BOREAL,
  semRolagemHorizontal,
  SENHA,
  verificarAcessibilidade,
} from './suporte';

test.beforeEach(async ({ page }) => {
  // Violação de CSP ou erro de script não pode passar despercebido. O navegador não escreve no console o eval bloqueado
  // que a própria biblioteca captura.
  await page.addInitScript(() => {
    document.addEventListener('securitypolicyviolation', (e) => {
      console.error(`Content Security Policy: ${e.violatedDirective} ${e.blockedURI}`);
    });
  });
  page.on('pageerror', (erro) => {
    throw erro;
  });
  page.on('console', (m) => {
    if (/Content Security Policy/i.test(m.text())) throw new Error(m.text());
  });
});

test('RF01 e RF23: administrador entra, vê só a própria organização e sai', async ({
  page,
}, info) => {
  await page.goto('/usuarios');
  await expect(page).toHaveURL('/entrar');
  await verificarAcessibilidade(page);
  await page.screenshot({ path: info.outputPath('login.png'), fullPage: true });

  await page.getByLabel('E-mail').fill('administrador@aurora.test');
  await page.getByLabel('Senha').fill(SENHA);
  await page.keyboard.press('Enter');

  await expect(page).toHaveURL('/usuarios');
  await expect(page).toHaveTitle('Usuários · CloudPath');
  await expect(page.getByRole('row')).toHaveCount(5);
  await expect(page.getByText('@boreal.test')).toHaveCount(0);
  await verificarAcessibilidade(page);
  await semRolagemHorizontal(page);
  await page.screenshot({ path: info.outputPath('usuarios.png'), fullPage: true });

  await page.getByRole('link', { name: 'Pessoa gestor de exemplo' }).click();
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Pessoa gestor de exemplo');
  await expect(page.getByRole('main')).toBeFocused();
  await verificarAcessibilidade(page);
  await page.screenshot({ path: info.outputPath('usuario.png'), fullPage: true });

  await page.getByRole('button', { name: 'Sair' }).click();
  await expect(page).toHaveURL('/entrar');
  await page.goto('/usuarios');
  await expect(page.getByRole('heading', { name: 'Entrar' })).toBeVisible();
});

test('T10: usuário de outra organização aparece como inexistente', async ({ page }) => {
  await entrar(page, 'administrador@aurora.test');
  await page.goto(`/usuarios/${ID_ANALISTA_BOREAL}`);
  await expect(page.getByText('Usuário não encontrado')).toBeVisible();

  await page.context().clearCookies();
  await entrar(page, 'administrador@boreal.test');
  await page.goto(`/usuarios/${ID_ANALISTA_BOREAL}`);
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Pessoa analista de exemplo');
});

for (const perfil of ['analista', 'gestor', 'pesquisador']) {
  test(`RF01: ${perfil} não acessa usuários`, async ({ page }) => {
    await entrar(page, `${perfil}@aurora.test`);
    await expect(page).toHaveURL(perfil === 'pesquisador' ? '/conta' : '/sistemas');
    expect((await page.request.get('/api/usuarios')).status()).toBe(403);
    await page.goto('/usuarios');
    await expect(page.getByRole('heading', { name: 'Acesso não permitido' })).toBeVisible();
    await verificarAcessibilidade(page);
  });
}

test('RNF01: sessão continua após expirar o acesso e cookies não são legíveis', async ({
  page,
}) => {
  await entrar(page, 'gestor@aurora.test');
  expect(await page.evaluate(() => document.cookie)).not.toContain('cp_');
  await page.context().clearCookies({ name: '__Secure-cp_acesso' });
  await page.reload();
  await expect(page.getByRole('heading', { name: 'Inventário' })).toBeVisible();
});

test('RNF01: duas abas renovam a sessão ao mesmo tempo sem encerrá-la', async ({ page }) => {
  await entrar(page, 'pesquisador@aurora.test');
  const outra = await page.context().newPage();
  await outra.goto('/conta');
  await page.context().clearCookies({ name: '__Secure-cp_acesso' });
  await Promise.all([page.reload(), outra.reload()]);
  await expect(page.getByRole('heading', { name: 'Minha conta' })).toBeVisible();
  await expect(outra.getByRole('heading', { name: 'Minha conta' })).toBeVisible();
});

test('RNF07: navegação por teclado', async ({ page, isMobile }, info) => {
  await page.goto('/entrar');
  await expect(page.getByLabel('E-mail')).toBeVisible();
  await page.keyboard.press('Tab');
  await expect(page.getByLabel('E-mail')).toBeFocused();
  await page.keyboard.type('analista@aurora.test');
  await page.keyboard.press('Tab');
  await page.keyboard.type(SENHA);
  await page.keyboard.press('Tab');
  await expect(page.getByRole('button', { name: 'Entrar' })).toBeFocused();
  await page.keyboard.press('Enter');
  await expect(page.getByRole('heading', { name: 'Inventário' })).toBeVisible();

  await page.reload();
  await expect(page.getByRole('heading', { name: 'Inventário' })).toBeVisible();
  await page.keyboard.press('Tab');
  await expect(page.getByRole('link', { name: 'Ir para o conteúdo' })).toBeFocused();
  await page.keyboard.press('Enter');
  await expect(page.getByRole('main')).toBeFocused();

  if (info.project.name === 'mobile' || isMobile) {
    const abrir = page.getByRole('button', { name: 'Abrir menu' });
    await abrir.focus();
    await page.keyboard.press('Enter');
    const menu = page.getByRole('dialog', { name: 'Menu' });
    await expect(menu).toBeVisible();
    await verificarAcessibilidade(page);
    await page.screenshot({ path: info.outputPath('menu.png') });
    await page.keyboard.press('Escape');
    await expect(menu).toBeHidden();
    await expect(abrir).toBeFocused();
  }
});

test('RNF13: cabeçalhos da página e da API', async ({ request }) => {
  const pagina = (await request.get('/')).headers();
  expect(pagina['content-security-policy']).toContain("script-src 'self'");
  expect(pagina['x-content-type-options']).toBe('nosniff');
  expect(pagina['referrer-policy']).toBe('no-referrer');
  const api = await request.get('/api/auth/me');
  expect(api.status()).toBe(401);
  expect(api.headers()['content-type']).toContain('application/problem+json');
  expect(api.headers()['content-security-policy']).toContain("default-src 'none'");
});
