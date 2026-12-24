import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { expect, test } from 'vitest';
import { abrir, json, problema, sessao, simularApi, vazio } from './suporte';

const semSessao = {
  'GET /api/auth/me': () => problema(401, 'NAO_AUTENTICADO'),
  'POST /api/auth/refresh': () => problema(401, 'NAO_AUTENTICADO'),
};

const usuario = (nome: string, ativo = true) => ({
  id: crypto.randomUUID(),
  nome,
  email: `${nome.toLowerCase()}@exemplo.test`,
  perfis: ['ANALISTA'],
  ativo,
  senhaDefinida: true,
  criadoEm: '2026-12-22T12:00:00Z',
  versao: 0,
});

const pagina = (itens: unknown[], numero = 0, totalPaginas = 1) =>
  json({ itens, pagina: numero, tamanho: 20, totalItens: itens.length, totalPaginas });

async function preencherLogin(email: string, senha: string) {
  await userEvent.type(await screen.findByLabelText('E-mail'), email);
  if (senha) await userEvent.type(screen.getByLabelText('Senha'), senha);
  await userEvent.click(screen.getByRole('button', { name: 'Entrar' }));
}

test('sem sessão vai ao login e, depois de entrar, volta ao destino', async () => {
  let entrou = false;
  simularApi({
    ...semSessao,
    'GET /api/auth/me': () =>
      entrou ? json(sessao('ADMINISTRADOR')) : problema(401, 'NAO_AUTENTICADO'),
    'POST /api/auth/login': () => {
      entrou = true;
      return vazio();
    },
    'GET /api/usuarios?page=1&size=20': () => pagina([usuario('Alex')], 1, 2),
  });
  const router = abrir('/usuarios?pagina=2');
  await preencherLogin('pessoa@exemplo.test', 'senha');
  expect(await screen.findByRole('link', { name: 'Alex' })).toBeInTheDocument();
  expect(router.state.location.pathname + router.state.location.search).toBe('/usuarios?pagina=2');
});

test('login valida campos e associa o erro ao campo', async () => {
  const chamadas = simularApi(semSessao);
  abrir('/entrar');
  await preencherLogin('invalido', '');
  const email = screen.getByLabelText('E-mail');
  await waitFor(() => expect(email).toBeInvalid());
  expect(email).toHaveAccessibleDescription('Informe um e-mail válido.');
  expect(screen.getByLabelText('Senha')).toHaveAccessibleDescription('Informe a senha.');
  expect(chamadas.some((c) => c.rota.includes('login'))).toBe(false);
});

test('login informa recusa e tempo de espera do bloqueio', async () => {
  let bloqueado = false;
  simularApi({
    ...semSessao,
    'POST /api/auth/login': () =>
      bloqueado
        ? problema(429, 'MUITAS_TENTATIVAS', 'Muitas tentativas', { 'Retry-After': '840' })
        : problema(401, 'CREDENCIAIS_INVALIDAS', 'E-mail ou senha inválidos'),
  });
  abrir('/entrar');
  await preencherLogin('pessoa@exemplo.test', 'errada');
  expect(await screen.findByRole('alert')).toHaveTextContent('E-mail ou senha inválidos');
  bloqueado = true;
  await userEvent.click(screen.getByRole('button', { name: 'Entrar' }));
  await waitFor(() =>
    expect(screen.getByRole('alert')).toHaveTextContent('Tente novamente em 14 minutos'),
  );
});

test('lista mostra situação em texto e navega entre páginas', async () => {
  simularApi({
    'GET /api/auth/me': () => json(sessao('ADMINISTRADOR')),
    'GET /api/usuarios?page=0&size=20': () => pagina([usuario('Alex', false)], 0, 2),
    'GET /api/usuarios?page=1&size=20': () => pagina([usuario('Bruna')], 1, 2),
  });
  abrir('/usuarios');
  const tabela = await screen.findByRole('table', { name: 'Usuários da organização' });
  expect(within(tabela).getByText('Desativado')).toBeInTheDocument();
  expect(screen.getByRole('button', { name: 'Anterior' })).toBeDisabled();
  await userEvent.click(screen.getByRole('button', { name: 'Próxima' }));
  expect(await screen.findByRole('link', { name: 'Bruna' })).toBeInTheDocument();
  expect(screen.getByRole('button', { name: 'Próxima' })).toBeDisabled();
});

test('falha ao listar mostra código de suporte e permite tentar de novo', async () => {
  let falhar = true;
  simularApi({
    'GET /api/auth/me': () => json(sessao('ADMINISTRADOR')),
    'GET /api/usuarios?page=0&size=20': () =>
      falhar ? problema(400, 'REQUISICAO_INVALIDA') : pagina([usuario('Alex')]),
  });
  abrir('/usuarios');
  expect(await screen.findByRole('alert')).toHaveTextContent('correlacao-1');
  falhar = false;
  await userEvent.click(screen.getByRole('button', { name: 'Tentar novamente' }));
  expect(await screen.findByRole('link', { name: 'Alex' })).toBeInTheDocument();
});

test('perfil sem permissão não vê o menu nem consulta a API', async () => {
  const chamadas = simularApi({ 'GET /api/auth/me': () => json(sessao('ANALISTA')) });
  abrir('/usuarios');
  expect(await screen.findByRole('heading', { name: 'Acesso não permitido' })).toBeInTheDocument();
  expect(screen.queryByRole('link', { name: 'Usuários' })).not.toBeInTheDocument();
  expect(chamadas.some((c) => c.rota.includes('usuarios'))).toBe(false);
});

test('usuário inexistente tem mensagem própria', async () => {
  const id = crypto.randomUUID();
  simularApi({
    'GET /api/auth/me': () => json(sessao('ADMINISTRADOR')),
    [`GET /api/usuarios/${id}`]: () => problema(404, 'NAO_ENCONTRADO'),
  });
  abrir(`/usuarios/${id}`);
  expect(await screen.findByText('Usuário não encontrado')).toBeInTheDocument();
  expect(screen.getByRole('link', { name: 'Voltar para Usuários' })).toHaveAttribute(
    'href',
    '/usuarios',
  );
});

test('sair volta ao login; falha avisa que a sessão continua aberta', async () => {
  let falhar = true;
  simularApi({
    'GET /api/auth/me': () => json(sessao('GESTOR')),
    'POST /api/auth/logout': () => (falhar ? problema(500, 'ERRO_INTERNO') : vazio()),
  });
  abrir('/conta');
  await userEvent.click(await screen.findByRole('button', { name: 'Sair' }));
  expect(await screen.findByRole('alert')).toHaveTextContent('continua aberta');
  falhar = false;
  await userEvent.click(screen.getByRole('button', { name: 'Sair' }));
  expect(await screen.findByRole('heading', { name: 'Entrar' })).toBeInTheDocument();
});
