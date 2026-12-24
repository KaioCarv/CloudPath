import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { expect, test } from 'vitest';
import { abrir, json, problema, sessao, simularApi, vazio } from './suporte';

const ID = '00000000-0000-4000-8000-000000000101';
const DESTINO = '00000000-0000-4000-8000-000000000102';
const ITEM = '00000000-0000-4000-8000-000000000201';
const LISTA = 'GET /api/sistemas?page=0&size=20';

const resumo = (nome = 'Portal', id = ID) => ({
  id,
  nome,
  ambiente: 'PRODUCAO',
  criticidade: 'CRITICA',
  situacao: 'SEM_AVALIACAO',
});
const sistema = (extra: object = {}) => ({
  ...resumo(),
  descricao: 'Matrículas',
  arquitetura: 'Cliente-servidor',
  criadoEm: '2026-12-23T12:00:00Z',
  atualizadoEm: '2026-12-23T12:00:00Z',
  versao: 3,
  ...extra,
});
const tecnologia = (extra: object = {}) => ({
  id: ITEM,
  tipo: 'Linguagem',
  nome: 'Java',
  versaoTecnologia: '8',
  evidencia: null,
  versao: 1,
  ...extra,
});
const dependencia = (extra: object = {}) => ({
  id: ITEM,
  origem: { id: ID, nome: 'Portal' },
  destino: { id: DESTINO, nome: 'Cadastro' },
  nomeExterno: null,
  tipo: 'API',
  criticidade: 'ALTA',
  descricao: 'Consulta',
  versao: 2,
  ...extra,
});
const pagina = (itens: unknown[], numero = 0, totalPaginas = 1, totalItens = itens.length) =>
  json({ itens, pagina: numero, tamanho: 20, totalItens, totalPaginas });

const perfil = (nome: string) => ({ 'GET /api/auth/me': () => json(sessao(nome)) });
const T = `/api/sistemas/${ID}/tecnologias`;
const D = `/api/sistemas/${ID}/dependencias`;
const detalhe = {
  [`GET /api/sistemas/${ID}/avaliacoes?page=0&size=20`]: () => pagina([]),
  [`GET /api/sistemas/${ID}`]: () => json(sistema()),
  [`GET ${T}?page=0&size=20`]: () => pagina([]),
  [`GET ${D}?sentido=SAIDA&page=0&size=20`]: () => pagina([]),
  [`GET ${D}?sentido=ENTRADA&page=0&size=20`]: () => pagina([]),
};

test('o início é o inventário, e só o analista vê ações de escrita', async () => {
  simularApi({ ...perfil('GESTOR'), [LISTA]: () => pagina([resumo()]), ...detalhe });
  const router = abrir('/');
  const linha = await screen.findByRole('row', { name: /Portal/ });
  expect(router.state.location.pathname).toBe('/sistemas');
  expect(linha).toHaveTextContent('PortalProduçãoCríticaSem avaliação');
  expect(screen.queryByRole('link', { name: 'Novo sistema' })).not.toBeInTheDocument();
  await userEvent.click(screen.getByRole('link', { name: 'Portal' }));
  expect(await screen.findByText('Nenhuma tecnologia registrada.')).toBeInTheDocument();
  expect(screen.getByText('Nenhum sistema do inventário depende deste.')).toBeInTheDocument();
  for (const nome of [/Editar/, /Excluir/, /Adicionar/]) {
    expect(screen.queryByRole('button', { name: nome })).not.toBeInTheDocument();
  }
  await router.navigate('/sistemas/novo');
  expect(await screen.findByRole('heading', { name: 'Acesso não permitido' })).toBeInTheDocument();
});

test('pesquisador não vê o inventário nem consulta a API', async () => {
  const chamadas = simularApi(perfil('PESQUISADOR'));
  const router = abrir('/');
  expect(await screen.findByRole('heading', { name: 'Minha conta' })).toBeInTheDocument();
  expect(screen.queryByRole('link', { name: 'Inventário' })).not.toBeInTheDocument();
  await router.navigate('/sistemas');
  expect(await screen.findByRole('heading', { name: 'Acesso não permitido' })).toBeInTheDocument();
  expect(chamadas.some((c) => c.rota.includes('sistemas'))).toBe(false);
});

test('filtros valem ao enviar, ficam na URL, voltam à primeira página e podem ser limpos', async () => {
  const chamadas = simularApi({
    ...perfil('ANALISTA'),
    [LISTA]: () => pagina([resumo()], 0, 3),
    'GET /api/sistemas?page=1&size=20': () => pagina([resumo('Segundo')], 1, 3),
    'GET /api/sistemas?nome=gest%C3%A3o&ambiente=HOMOLOGACAO&situacao=REVISADA&page=0&size=20':
      () => pagina([]),
  });
  // Valor desconhecido na URL não chega à API.
  const router = abrir('/sistemas?ambiente=LUA&pagina=2');
  expect(await screen.findByRole('link', { name: 'Segundo' })).toBeInTheDocument();
  await userEvent.type(screen.getByLabelText('Nome'), ' gestão ');
  await userEvent.selectOptions(screen.getByLabelText('Ambiente'), 'Homologação');
  await userEvent.selectOptions(screen.getByLabelText('Avaliação'), 'Revisada');
  expect(chamadas.filter((c) => c.rota.includes('sistemas'))).toHaveLength(1);
  await userEvent.click(screen.getByRole('button', { name: 'Filtrar' }));
  expect(await screen.findByText('Nenhum sistema corresponde aos filtros')).toBeInTheDocument();
  expect(new URLSearchParams(router.state.location.search).has('pagina')).toBe(false);
  await userEvent.click(screen.getByRole('button', { name: 'Limpar filtros' }));
  expect(await screen.findByRole('link', { name: 'Portal' })).toBeInTheDocument();
  expect(screen.getByLabelText('Nome')).toHaveValue('');
  expect(router.state.location.search).toBe('');
});

test('inventário vazio e falha ao carregar têm mensagens próprias', async () => {
  let falhar = true;
  simularApi({
    ...perfil('ANALISTA'),
    [LISTA]: () => (falhar ? problema(400, 'REQUISICAO_INVALIDA') : pagina([])),
  });
  abrir('/sistemas');
  expect(await screen.findByRole('alert')).toHaveTextContent('correlacao-1');
  falhar = false;
  await userEvent.click(screen.getByRole('button', { name: 'Tentar novamente' }));
  expect(await screen.findByText('Nenhum sistema cadastrado')).toBeInTheDocument();
});

test('cadastro exige descrição e escolhas, e envia os dados', async () => {
  const chamadas = simularApi({
    ...perfil('ANALISTA'),
    ...detalhe,
    'POST /api/sistemas': () => json(sistema(), 201),
  });
  abrir('/sistemas/novo');
  const cadastrar = await screen.findByRole('button', { name: 'Cadastrar' });
  await userEvent.click(cadastrar);
  await waitFor(() => expect(screen.getByLabelText('Nome')).toBeInvalid());
  expect(screen.getByLabelText('Descrição')).toHaveAccessibleDescription(/Informe a descrição\./);
  expect(screen.getByLabelText('Arquitetura (opcional)')).toBeValid();
  expect(screen.getByLabelText('Ambiente')).toHaveAccessibleDescription(/Escolha o ambiente\./);
  expect(screen.getByLabelText('Criticidade')).toHaveAccessibleDescription(/Escolha a crit/);
  expect(chamadas.some((c) => c.rota.startsWith('POST'))).toBe(false);

  await userEvent.type(screen.getByLabelText('Nome'), 'Portal');
  await userEvent.selectOptions(screen.getByLabelText('Ambiente'), 'Produção');
  await userEvent.selectOptions(screen.getByLabelText('Criticidade'), 'Crítica');
  await userEvent.type(screen.getByLabelText('Descrição'), ' Matrículas ');
  await userEvent.click(cadastrar);
  expect(await screen.findByText(/Sistema cadastrado/)).toBeInTheDocument();
  expect(chamadas.find((c) => c.rota.startsWith('POST'))?.corpo).toEqual({
    nome: 'Portal',
    descricao: 'Matrículas',
    arquitetura: '',
    ambiente: 'PRODUCAO',
    criticidade: 'CRITICA',
  });
});

test('T17: conflito de versão preserva o digitado até carregar os dados atuais', async () => {
  let atual = sistema();
  const chamadas = simularApi({
    ...perfil('ANALISTA'),
    [`GET /api/sistemas/${ID}`]: () => json(atual),
    [`PATCH /api/sistemas/${ID}`]: () =>
      problema(409, 'CONFLITO_DE_VERSAO', 'O registro foi alterado por outra pessoa'),
  });
  abrir(`/sistemas/${ID}/editar`);
  const nome = await screen.findByLabelText('Nome');
  await userEvent.clear(nome);
  await userEvent.type(nome, 'Meu texto');
  atual = sistema({ nome: 'Portal novo', versao: 4 });
  await userEvent.click(screen.getByRole('button', { name: 'Salvar' }));
  expect(await screen.findByRole('alert')).toHaveTextContent('alterado por outra pessoa');
  expect(screen.getByLabelText('Nome')).toHaveValue('Meu texto');
  expect(chamadas.find((c) => c.rota.startsWith('PATCH'))?.corpo).toMatchObject({ versao: 3 });
  await userEvent.click(screen.getByRole('button', { name: /carregar dados atuais/ }));
  await waitFor(() => expect(screen.getByLabelText('Nome')).toHaveValue('Portal novo'));
});

test('excluir pede confirmação, lista os dependentes na recusa e volta ao inventário', async () => {
  let recusar = true;
  const chamadas = simularApi({
    ...perfil('ANALISTA'),
    ...detalhe,
    [LISTA]: () => pagina([]),
    [`DELETE /api/sistemas/${ID}?versao=3`]: () =>
      recusar
        ? problema(
            409,
            'SISTEMA_EM_USO',
            'Outros sistemas dependem deste',
            {},
            { dependentes: [{ id: DESTINO, nome: 'Folha' }] },
          )
        : vazio(),
  });
  abrir(`/sistemas/${ID}`);
  await userEvent.click(await screen.findByRole('button', { name: 'Excluir' }));
  const dialogo = screen.getByRole('dialog', { name: 'Excluir Portal?' });
  expect(chamadas.some((c) => c.rota.startsWith('DELETE'))).toBe(false);
  await userEvent.click(within(dialogo).getByRole('button', { name: 'Excluir' }));
  expect(await within(dialogo).findByRole('alert')).toHaveTextContent('Outros sistemas dependem');
  const lista = within(dialogo).getByRole('list', { name: 'Sistemas dependentes' });
  expect(within(lista).getByRole('link', { name: 'Folha' })).toHaveAttribute(
    'href',
    `/sistemas/${DESTINO}`,
  );
  recusar = false;
  await userEvent.click(within(dialogo).getByRole('button', { name: 'Excluir' }));
  expect(await screen.findByText('Portal foi excluído do inventário.')).toBeInTheDocument();
});

test('RF03: adiciona, edita com conflito e remove uma tecnologia', async () => {
  let itens: unknown[] = [];
  let conflito = true;
  const chamadas = simularApi({
    ...perfil('ANALISTA'),
    ...detalhe,
    [`GET ${T}?page=0&size=20`]: () => pagina(itens),
    [`POST ${T}`]: () => {
      itens = [tecnologia()];
      return json(itens[0], 201);
    },
    [`PATCH ${T}/${ITEM}`]: () => {
      if (conflito) return problema(409, 'CONFLITO_DE_VERSAO', 'Alterado por outra pessoa');
      itens = [tecnologia({ versaoTecnologia: '21', versao: 3 })];
      return json(itens[0]);
    },
    [`DELETE ${T}/${ITEM}?versao=3`]: () => {
      itens = [];
      return vazio();
    },
  });
  abrir(`/sistemas/${ID}`);
  const secao = await screen.findByRole('region', { name: 'Tecnologias' });
  const adicionar = await within(secao).findByRole('button', { name: 'Adicionar tecnologia' });
  await userEvent.click(adicionar);
  const novo = screen.getByRole('dialog', { name: 'Adicionar tecnologia' });
  await userEvent.click(within(novo).getByRole('button', { name: 'Salvar' }));
  expect(await within(novo).findByText('Informe o tipo.')).toBeInTheDocument();
  await userEvent.type(within(novo).getByLabelText('Nome'), 'Java');
  await userEvent.type(within(novo).getByLabelText('Tipo'), 'Linguagem');
  await userEvent.click(within(novo).getByRole('button', { name: 'Salvar' }));
  expect(await screen.findByText('Registro adicionado.')).toBeInTheDocument();
  expect(adicionar).toHaveFocus();

  await userEvent.click(await screen.findByRole('button', { name: 'Editar Java' }));
  const edicao = screen.getByRole('dialog', { name: 'Editar Java' });
  const versao = within(edicao).getByLabelText('Versão (opcional)');
  await userEvent.clear(versao);
  await userEvent.type(versao, '21');
  itens = [tecnologia({ versaoTecnologia: '11', versao: 2 })];
  await userEvent.click(within(edicao).getByRole('button', { name: 'Salvar' }));
  expect(await within(edicao).findByRole('alert')).toHaveTextContent('Alterado por outra pessoa');
  expect(versao).toHaveValue('21');
  await userEvent.click(within(edicao).getByRole('button', { name: /carregar dados atuais/ }));
  await waitFor(() => expect(versao).toHaveValue('11'));
  conflito = false;
  await userEvent.click(within(edicao).getByRole('button', { name: 'Salvar' }));
  expect(await screen.findByText('Alterações salvas.')).toBeInTheDocument();
  expect(chamadas.findLast((c) => c.rota.startsWith('PATCH'))?.corpo).toMatchObject({ versao: 2 });

  await screen.findByRole('cell', { name: '21' });
  await userEvent.click(screen.getByRole('button', { name: 'Remover Java' }));
  const confirmacao = screen.getByRole('dialog', { name: 'Remover Java?' });
  await userEvent.click(within(confirmacao).getByRole('button', { name: 'Remover' }));
  expect(await screen.findByText('Java: registro removido.')).toBeInTheDocument();
  await waitFor(() => expect(screen.getByRole('heading', { name: 'Tecnologias' })).toHaveFocus());
});

test('RF04: escolhe o destino pela busca ou informa um serviço externo', async () => {
  const chamadas = simularApi({
    ...perfil('ANALISTA'),
    ...detalhe,
    'GET /api/sistemas?page=0&size=50': () =>
      pagina([resumo(), resumo('Cadastro', DESTINO)], 0, 2, 60),
    'GET /api/sistemas?nome=xyz&page=0&size=50': () => pagina([]),
    [`POST ${D}`]: () => json(dependencia(), 201),
  });
  abrir(`/sistemas/${ID}`);
  await userEvent.click(await screen.findByRole('button', { name: 'Adicionar dependência' }));
  let dialogo = within(screen.getByRole('dialog'));
  const destino = dialogo.getByLabelText('Sistema de destino');
  await within(destino).findByRole('option', { name: 'Cadastro' });
  expect(destino).toHaveAccessibleDescription(/Mostrando os 50 primeiros/);
  // O próprio sistema não é oferecido.
  expect(within(destino).queryByRole('option', { name: 'Portal' })).not.toBeInTheDocument();
  await userEvent.click(dialogo.getByRole('button', { name: 'Salvar' }));
  await waitFor(() => expect(destino).toHaveAccessibleDescription(/Escolha o sistema de destino/));
  expect(dialogo.getByLabelText('Descrição')).toHaveAccessibleDescription(/Informe a descrição\./);

  await userEvent.selectOptions(destino, 'Cadastro');
  // Mudar a busca não desfaz a escolha, e Enter nela não envia o formulário.
  await userEvent.type(dialogo.getByLabelText('Buscar sistema'), 'xyz{Enter}');
  await waitFor(() => expect(destino).toHaveAccessibleDescription(/Nenhum sistema encontrado/));
  expect(destino).toHaveValue(DESTINO);
  await userEvent.type(dialogo.getByLabelText('Tipo'), 'API');
  await userEvent.type(dialogo.getByLabelText('Descrição'), 'Consulta');
  await userEvent.selectOptions(dialogo.getByLabelText('Criticidade'), 'Alta');
  await userEvent.click(dialogo.getByRole('button', { name: 'Salvar' }));
  await screen.findByText('Registro adicionado.');

  await userEvent.click(screen.getByRole('button', { name: 'Adicionar dependência' }));
  dialogo = within(screen.getByRole('dialog'));
  await userEvent.click(dialogo.getByRole('radio', { name: 'Serviço externo' }));
  await userEvent.type(dialogo.getByLabelText('Nome do serviço externo'), 'Receita');
  await userEvent.type(dialogo.getByLabelText('Tipo'), 'Troca de arquivos');
  await userEvent.type(dialogo.getByLabelText('Descrição'), 'Envio mensal');
  await userEvent.selectOptions(dialogo.getByLabelText('Criticidade'), 'Baixa');
  await userEvent.click(dialogo.getByRole('button', { name: 'Salvar' }));
  await screen.findByText('Registro adicionado.');
  expect(chamadas.filter((c) => c.rota.startsWith('POST')).map((c) => c.corpo)).toEqual([
    { destinoId: DESTINO, tipo: 'API', criticidade: 'ALTA', descricao: 'Consulta' },
    {
      nomeExterno: 'Receita',
      tipo: 'Troca de arquivos',
      criticidade: 'BAIXA',
      descricao: 'Envio mensal',
    },
  ]);
});

test('dependências internas têm link, e externas são identificadas em texto', async () => {
  simularApi({
    ...perfil('ADMINISTRADOR'),
    ...detalhe,
    [`GET ${D}?sentido=SAIDA&page=0&size=20`]: () =>
      pagina([
        dependencia(),
        dependencia({ id: crypto.randomUUID(), destino: null, nomeExterno: 'Receita' }),
      ]),
  });
  abrir(`/sistemas/${ID}`);
  const secao = within(await screen.findByRole('region', { name: 'Dependências', hidden: false }));
  expect(await secao.findByRole('link', { name: 'Cadastro' })).toHaveAttribute(
    'href',
    `/sistemas/${DESTINO}`,
  );
  expect(secao.getByRole('row', { name: /Receita/ })).toHaveTextContent('Receita Externo');
  expect(secao.queryByRole('button')).not.toBeInTheDocument();
});

test('sistema inexistente tem mensagem própria', async () => {
  simularApi({
    ...perfil('GESTOR'),
    [`GET /api/sistemas/${ID}`]: () => problema(404, 'NAO_ENCONTRADO'),
  });
  abrir(`/sistemas/${ID}`);
  expect(await screen.findByText('Sistema não encontrado')).toBeInTheDocument();
});
