import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { expect, test } from 'vitest';
import { abrir, json, problema, sessao, simularApi, vazio } from './suporte';

const ID = '00000000-0000-4000-8000-000000000009';
const usuario = (extra: object = {}) => ({
  id: ID,
  nome: 'Bruna',
  email: 'bruna@exemplo.test',
  perfis: ['ANALISTA'],
  ativo: true,
  senhaDefinida: true,
  criadoEm: '2026-12-23T12:00:00Z',
  versao: 3,
  ...extra,
});
const admin = { 'GET /api/auth/me': () => json(sessao('ADMINISTRADOR')) };
const campoInvalido = (campo: string, mensagem: string) => () =>
  json({ codigo: 'DADOS_INVALIDOS', title: 'x', camposInvalidos: [{ campo, mensagem }] }, 400);

test('criar valida, envia os perfis escolhidos e informa que o convite saiu', async () => {
  const novo = usuario({ senhaDefinida: false, versao: 0 });
  const chamadas = simularApi({
    ...admin,
    'POST /api/usuarios': () => json({ usuario: novo, conviteEnviado: true }, 201),
    [`GET /api/usuarios/${ID}`]: () => json(novo),
  });
  abrir('/usuarios/novo');
  const criar = await screen.findByRole('button', { name: 'Criar e convidar' });
  await userEvent.click(criar);
  expect(await screen.findByText('Escolha ao menos um perfil.')).toBeInTheDocument();
  expect(screen.getByRole('group', { name: 'Perfis' })).toHaveAccessibleDescription(
    'Escolha ao menos um perfil.',
  );
  expect(chamadas.some((c) => c.rota.startsWith('POST'))).toBe(false);

  await userEvent.type(screen.getByLabelText('Nome'), 'Bruna');
  await userEvent.type(screen.getByLabelText('E-mail'), 'bruna@exemplo.test');
  await userEvent.click(screen.getByRole('checkbox', { name: 'Analista' }));
  await userEvent.click(screen.getByRole('checkbox', { name: 'Gestor' }));
  await userEvent.click(criar);
  expect(await screen.findByText(/convite foi enviado/)).toBeInTheDocument();
  expect(screen.getByText('Convite pendente')).toBeInTheDocument();
  expect(chamadas.find((c) => c.rota === 'POST /api/usuarios')?.corpo).toEqual({
    nome: 'Bruna',
    email: 'bruna@exemplo.test',
    perfis: ['ANALISTA', 'GESTOR'],
  });
});

test('convite não enviado gera aviso e pode ser reenviado', async () => {
  const novo = usuario({ senhaDefinida: false });
  let falhar = true;
  simularApi({
    ...admin,
    'POST /api/usuarios': () => json({ usuario: novo, conviteEnviado: false }, 201),
    [`GET /api/usuarios/${ID}`]: () => json(novo),
    [`POST /api/usuarios/${ID}/convite`]: () =>
      falhar ? problema(503, 'EMAIL_NAO_ENVIADO', 'Não foi possível enviar o e-mail') : vazio(),
  });
  abrir('/usuarios/novo');
  await userEvent.type(await screen.findByLabelText('Nome'), 'Bruna');
  await userEvent.type(screen.getByLabelText('E-mail'), 'bruna@exemplo.test');
  await userEvent.click(screen.getByRole('checkbox', { name: 'Analista' }));
  await userEvent.click(screen.getByRole('button', { name: 'Criar e convidar' }));
  expect(await screen.findByText(/não pôde ser enviado/)).toBeInTheDocument();
  await userEvent.click(screen.getByRole('button', { name: 'Reenviar convite' }));
  expect(await screen.findByRole('alert')).toHaveTextContent('Não foi possível enviar o e-mail');
  falhar = false;
  await userEvent.click(screen.getByRole('button', { name: 'Reenviar convite' }));
  expect(await screen.findByText(/Novo convite enviado/)).toBeInTheDocument();
});

test('e-mail em uso aparece no campo', async () => {
  simularApi({
    ...admin,
    [`GET /api/usuarios/${ID}`]: () => json(usuario()),
    [`PATCH /api/usuarios/${ID}`]: () => problema(409, 'EMAIL_EM_USO'),
  });
  abrir(`/usuarios/${ID}/editar`);
  await userEvent.click(await screen.findByRole('button', { name: 'Salvar' }));
  const email = screen.getByLabelText('E-mail');
  await waitFor(() => expect(email).toHaveAccessibleDescription('Este e-mail já está em uso.'));
  expect(email).toHaveFocus();
  expect(screen.queryByRole('alert')).not.toBeInTheDocument();
});

test('conflito de versão preserva o digitado até a pessoa carregar os dados atuais', async () => {
  let atual = usuario();
  const chamadas = simularApi({
    ...admin,
    [`GET /api/usuarios/${ID}`]: () => json(atual),
    [`PATCH /api/usuarios/${ID}`]: () =>
      problema(409, 'CONFLITO_DE_VERSAO', 'O registro foi alterado por outra pessoa'),
  });
  abrir(`/usuarios/${ID}/editar`);
  const nome = await screen.findByLabelText('Nome');
  expect(screen.getByRole('checkbox', { name: 'Analista' })).toBeChecked();
  await userEvent.clear(nome);
  await userEvent.type(nome, 'Meu texto');
  atual = usuario({ nome: 'Bruna Alterada', versao: 4 });
  await userEvent.click(screen.getByRole('button', { name: 'Salvar' }));
  expect(await screen.findByRole('alert')).toHaveTextContent('alterado por outra pessoa');
  expect(screen.getByLabelText('Nome')).toHaveValue('Meu texto');
  expect(chamadas.find((c) => c.rota.startsWith('PATCH'))?.corpo).toMatchObject({ versao: 3 });
  await userEvent.click(screen.getByRole('button', { name: /carregar dados atuais/ }));
  await waitFor(() => expect(screen.getByLabelText('Nome')).toHaveValue('Bruna Alterada'));
});

test('desativar pede confirmação e mostra a recusa no diálogo', async () => {
  let recusar = true;
  let atual = usuario();
  const chamadas = simularApi({
    ...admin,
    [`GET /api/usuarios/${ID}`]: () => json(atual),
    [`PATCH /api/usuarios/${ID}`]: () => {
      if (recusar) return problema(409, 'ULTIMO_ADMINISTRADOR', 'Mantenha um administrador');
      atual = usuario({ ativo: false, versao: 4 });
      return json(atual);
    },
  });
  abrir(`/usuarios/${ID}`);
  await userEvent.click(await screen.findByRole('button', { name: 'Desativar' }));
  const dialogo = screen.getByRole('dialog', { name: 'Desativar Bruna?' });
  expect(chamadas.some((c) => c.rota.startsWith('PATCH'))).toBe(false);
  await userEvent.click(within(dialogo).getByRole('button', { name: 'Desativar' }));
  expect(await within(dialogo).findByRole('alert')).toHaveTextContent('Mantenha um administrador');
  recusar = false;
  await userEvent.click(within(dialogo).getByRole('button', { name: 'Desativar' }));
  expect(await screen.findByText('Usuário desativado.')).toBeInTheDocument();
  expect(dialogo).not.toHaveAttribute('open');
  expect(screen.getByRole('button', { name: 'Reativar' })).toBeInTheDocument();
  expect(chamadas.findLast((c) => c.rota.startsWith('PATCH'))?.corpo).toEqual({
    versao: 3,
    ativo: false,
  });
});

const semSessao = {
  'GET /api/auth/me': () => problema(401, 'NAO_AUTENTICADO'),
  'POST /api/auth/refresh': () => problema(401, 'NAO_AUTENTICADO'),
};

async function preencherSenha(senha: string, confirmacao = senha) {
  await userEvent.type(await screen.findByLabelText('Nova senha'), senha);
  await userEvent.type(screen.getByLabelText('Repita a nova senha'), confirmacao);
  await userEvent.click(screen.getByRole('button', { name: 'Definir senha' }));
}

test('definir senha usa o token do link, encerra a sessão do navegador e volta ao login', async () => {
  const chamadas = simularApi({
    ...semSessao,
    'POST /api/auth/senha/redefinir': vazio,
    'POST /api/auth/logout': vazio,
  });
  const router = abrir('/definir-senha#token-do-link');
  await preencherSenha('girafa azul no telhado');
  expect(await screen.findByText(/Senha definida/)).toBeInTheDocument();
  expect(router.state.location.pathname).toBe('/entrar');
  expect(router.state.location.hash).toBe('');
  expect(chamadas.find((c) => c.rota.endsWith('redefinir'))?.corpo).toEqual({
    token: 'token-do-link',
    senha: 'girafa azul no telhado',
  });
  expect(chamadas.some((c) => c.rota === 'POST /api/auth/logout')).toBe(true);
});

test('definir senha valida tamanho, confirmação e recusa do servidor no campo', async () => {
  simularApi({
    'POST /api/auth/senha/redefinir': campoInvalido('senha', 'é muito comum. Escolha outra'),
  });
  abrir('/definir-senha#token');
  await preencherSenha('curta', 'diferente');
  const senha = screen.getByLabelText('Nova senha');
  await waitFor(() => expect(senha).toBeInvalid());
  expect(senha).toHaveAccessibleDescription(/Use ao menos 12 caracteres/);
  await userEvent.clear(senha);
  await userEvent.clear(screen.getByLabelText('Repita a nova senha'));
  await preencherSenha('1qaz2wsx3edc');
  await waitFor(() => expect(senha).toHaveAccessibleDescription(/É muito comum. Escolha outra\.$/));
});

async function preencherTroca(atual: string, nova: string, confirmacao = nova) {
  const campos = { 'Senha atual': atual, 'Nova senha': nova, 'Repita a nova senha': confirmacao };
  for (const [rotulo, valor] of Object.entries(campos)) {
    const campo = await screen.findByLabelText(rotulo);
    await userEvent.clear(campo);
    if (valor) await userEvent.type(campo, valor);
  }
  await userEvent.click(screen.getByRole('button', { name: 'Alterar senha' }));
}

test('alterar senha envia a atual e a nova, avisa e limpa os campos', async () => {
  const chamadas = simularApi({ ...admin, 'POST /api/auth/senha/alterar': vazio });
  abrir('/conta');
  await preencherTroca('', 'curta', 'diferente');
  const atual = screen.getByLabelText('Senha atual');
  await waitFor(() => expect(atual).toHaveAccessibleDescription('Informe a senha atual.'));
  expect(chamadas.some((c) => c.rota.startsWith('POST'))).toBe(false);

  await preencherTroca('senha de hoje', 'girafa azul no telhado');
  expect(await screen.findByRole('status')).toHaveTextContent('Senha alterada.');
  expect(chamadas.find((c) => c.rota.startsWith('POST'))?.corpo).toEqual({
    senhaAtual: 'senha de hoje',
    senha: 'girafa azul no telhado',
  });
  for (const rotulo of ['Senha atual', 'Nova senha', 'Repita a nova senha']) {
    expect(screen.getByLabelText(rotulo)).toHaveValue('');
  }
  expect(atual).toHaveAttribute('autocomplete', 'current-password');
});

test('alterar senha mostra a recusa no campo certo e a espera por excesso de tentativas', async () => {
  let resposta = campoInvalido('senhaAtual', 'está incorreta');
  simularApi({ ...admin, 'POST /api/auth/senha/alterar': () => resposta() });
  abrir('/conta');
  await preencherTroca('errada', 'girafa azul no telhado');
  const atual = await screen.findByLabelText('Senha atual');
  await waitFor(() => expect(atual).toHaveAccessibleDescription('Está incorreta.'));
  expect(atual).toHaveFocus();
  expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  resposta = () => problema(429, 'MUITAS_TENTATIVAS', 'x', { 'Retry-After': '120' });
  await preencherTroca('errada', 'girafa azul no telhado');
  expect(await screen.findByRole('alert')).toHaveTextContent('Tente novamente em 2 minutos.');
});

test('link ausente ou recusado oferece pedir outro', async () => {
  simularApi({ 'POST /api/auth/senha/redefinir': () => problema(400, 'LINK_INVALIDO') });
  const router = abrir('/definir-senha');
  expect(await screen.findByRole('alert')).toHaveTextContent('incompleto, expirou ou já foi usado');
  expect(screen.queryByLabelText('Nova senha')).not.toBeInTheDocument();
  await router.navigate('/definir-senha#usado');
  await preencherSenha('girafa azul no telhado');
  await userEvent.click(await screen.findByRole('link', { name: 'Peça um novo link' }));
  expect(await screen.findByRole('heading', { name: 'Recuperar senha' })).toBeInTheDocument();
});

test('recuperar senha não afirma que a conta existe e informa a espera', async () => {
  let bloqueado = false;
  simularApi({
    'POST /api/auth/senha/solicitar': () =>
      bloqueado
        ? problema(429, 'MUITAS_TENTATIVAS', 'x', { 'Retry-After': '60' })
        : new Response(null, { status: 202 }),
  });
  abrir('/recuperar-senha');
  await userEvent.type(await screen.findByLabelText('E-mail'), 'bruna@exemplo.test');
  await userEvent.click(screen.getByRole('button', { name: 'Enviar link' }));
  expect(await screen.findByText(/Se houver uma conta ativa/)).toBeInTheDocument();
  bloqueado = true;
  await userEvent.click(screen.getByRole('button', { name: 'Enviar link' }));
  expect(await screen.findByRole('alert')).toHaveTextContent('Tente novamente em 1 minuto.');
});
