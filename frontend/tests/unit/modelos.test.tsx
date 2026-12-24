import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { expect, test } from 'vitest';
import { abrir, json, problema, sessao, simularApi } from './suporte';

const WER = '00000000-0000-4000-8000-202500000001';
const ID = '00000000-0000-4000-8000-000000000301';
const LISTA = 'GET /api/modelos?page=0&size=20';
const BASES = 'GET /api/modelos?status=PUBLICADO&page=0&size=100';

const wer = {
  id: WER,
  identificador: 'WER-2025-v1',
  global: true,
  status: 'PUBLICADO',
  publicadoEm: '2026-12-24T12:00:00Z',
};
const rascunho = {
  ...wer,
  id: ID,
  identificador: 'v-2',
  global: false,
  status: 'RASCUNHO',
  publicadoEm: null,
};
const criterio = (codigo: string, sim: string | null, nao: string | null) => ({
  codigo,
  dimensao: `Dimensão ${codigo}`,
  pergunta: `Pergunta ${codigo}?`,
  sim,
  nao,
});
const modelo = (extra: object = {}) => ({
  ...rascunho,
  descricao: 'Ajuste',
  base: { id: WER, identificador: 'WER-2025-v1' },
  criadoEm: '2026-12-24T12:00:00Z',
  atualizadoEm: '2026-12-24T12:00:00Z',
  versao: 3,
  arvore: {
    inicial: 'DC5',
    criterios: [criterio('DC5', 'DC6', 'RETAIN'), criterio('DC6', 'REARCHITECT', null)],
  },
  ...extra,
});
const publicado = (extra: object = {}) =>
  modelo({ status: 'PUBLICADO', publicadoEm: '2026-12-24T13:00:00Z', versao: 4, ...extra });
const pagina = (...itens: unknown[]) =>
  json({ itens, pagina: 0, tamanho: 20, totalItens: itens.length, totalPaginas: 1 });
const perfil = (nome: string) => ({ 'GET /api/auth/me': () => json(sessao(nome)) });
const M = `/api/modelos/${ID}`;

test('RF14: gestor consulta a árvore na ordem do servidor, sem ações de escrita', async () => {
  simularApi({
    ...perfil('GESTOR'),
    [LISTA]: () => pagina(wer),
    [`GET /api/modelos/${WER}`]: () => json(publicado({ ...wer, base: null })),
  });
  const router = abrir('/modelos');
  const linha = await screen.findByRole('row', { name: /WER-2025-v1/ });
  expect(linha).toHaveTextContent(/WER-2025-v1CloudPathPublicado/);
  expect(screen.queryByRole('link', { name: 'Nova versão' })).not.toBeInTheDocument();
  await userEvent.click(within(linha).getByRole('link'));
  const tabela = await screen.findByRole('table', { name: 'Critérios da árvore de decisão' });
  expect(
    within(tabela)
      .getAllByRole('row')
      .map((l) => l.textContent),
  ).toEqual([
    'CritérioSe simSe não',
    'DC5 Dimensão DC5 InícioPergunta DC5?DC6Retain',
    'DC6 Dimensão DC6 Pergunta DC6?RearchitectNão definido',
  ]);
  expect(screen.queryByRole('button', { name: /Publicar|Validar/ })).not.toBeInTheDocument();
  expect(screen.queryByRole('link', { name: /Editar|Criar versão/ })).not.toBeInTheDocument();
  await router.navigate(`/modelos/${WER}/editar`);
  expect(await screen.findByRole('heading', { name: 'Acesso não permitido' })).toBeInTheDocument();
});

test('pesquisador não vê os modelos', async () => {
  const chamadas = simularApi(perfil('PESQUISADOR'));
  abrir('/modelos');
  expect(await screen.findByRole('heading', { name: 'Acesso não permitido' })).toBeInTheDocument();
  expect(screen.queryByRole('link', { name: 'Modelos de decisão' })).not.toBeInTheDocument();
  expect(chamadas.some((c) => c.rota.includes('modelos'))).toBe(false);
});

test('nova versão parte da base escolhida e mostra a recusa do identificador', async () => {
  let recusar = true;
  const chamadas = simularApi({
    ...perfil('ADMINISTRADOR'),
    [`GET /api/modelos/${WER}`]: () => json(publicado({ ...wer, base: null })),
    [BASES]: () => pagina(wer),
    'POST /api/modelos': () =>
      recusar
        ? problema(409, 'IDENTIFICADOR_EM_USO', 'Já existe um modelo com este identificador')
        : json(modelo(), 201),
    [`GET ${M}`]: () => json(modelo()),
  });
  abrir(`/modelos/${WER}`);
  await userEvent.click(await screen.findByRole('link', { name: 'Criar versão a partir desta' }));
  expect(await screen.findByLabelText('Modelo de base')).toHaveValue(WER);
  const criar = screen.getByRole('button', { name: 'Criar rascunho' });
  await userEvent.type(screen.getByLabelText('Identificador'), 'versão 2');
  await userEvent.click(criar);
  await waitFor(() => expect(screen.getByLabelText('Identificador')).toBeInvalid());
  expect(screen.getByLabelText('Descrição')).toHaveAccessibleDescription(/Informe a descrição\./);
  expect(chamadas.some((c) => c.rota.startsWith('POST'))).toBe(false);

  await userEvent.clear(screen.getByLabelText('Identificador'));
  await userEvent.type(screen.getByLabelText('Identificador'), 'v2x');
  await userEvent.type(screen.getByLabelText('Descrição'), ' Ajuste ');
  await userEvent.click(criar);
  expect(await screen.findByRole('alert')).toHaveTextContent('Já existe um modelo');
  recusar = false;
  await userEvent.click(criar);
  expect(await screen.findByText(/Rascunho criado/)).toBeInTheDocument();
  expect(chamadas.findLast((c) => c.rota.startsWith('POST'))?.corpo).toEqual({
    modeloBaseId: WER,
    identificador: 'v2x',
    descricao: 'Ajuste',
  });
});

test('T12: validação e publicação recusada listam os problemas; publicar é definitivo', async () => {
  let atual = modelo();
  const problemas = [
    { tipo: 'TRANSICAO_AUSENTE', no: 'DC6', mensagem: 'DC6 não tem destino para Não.' },
  ];
  let valido = false;
  const chamadas = simularApi({
    ...perfil('ADMINISTRADOR'),
    [`GET ${M}`]: () => json(atual),
    [`POST ${M}/validar`]: () => json({ valido, problemas: valido ? [] : problemas }),
    [`POST ${M}/publicar`]: () => {
      if (!valido)
        return problema(409, 'MODELO_INVALIDO', 'A árvore tem problemas', {}, { problemas });
      atual = publicado();
      return json(atual);
    },
  });
  abrir(`/modelos/${ID}`);
  await userEvent.click(await screen.findByRole('button', { name: 'Validar' }));
  expect(await screen.findByRole('list', { name: 'Problemas da árvore' })).toHaveTextContent(
    'DC6 não tem destino para Não.',
  );

  await userEvent.click(screen.getByRole('button', { name: 'Publicar' }));
  const dialogo = within(screen.getByRole('dialog', { name: 'Publicar v-2?' }));
  expect(chamadas.some((c) => c.rota.endsWith('publicar'))).toBe(false);
  await userEvent.click(dialogo.getByRole('button', { name: 'Publicar' }));
  expect(await dialogo.findByRole('alert')).toHaveTextContent('DC6 não tem destino para Não.');

  valido = true;
  await userEvent.click(dialogo.getByRole('button', { name: 'Publicar' }));
  const aviso = await screen.findByText(/Modelo publicado\. A partir de agora/);
  expect(chamadas.findLast((c) => c.rota.endsWith('publicar'))?.corpo).toEqual({ versao: 3 });
  expect(screen.queryByRole('button', { name: /Publicar|Validar/ })).not.toBeInTheDocument();
  expect(screen.queryByRole('list', { name: 'Problemas da árvore' })).not.toBeInTheDocument();
  await waitFor(() => expect(document.activeElement).toContainElement(aviso));
});

test('publicação usa a versão vista ao abrir o diálogo, mesmo que os dados mudem', async () => {
  let atual = modelo();
  const chamadas = simularApi({
    ...perfil('ADMINISTRADOR'),
    [`GET ${M}`]: () => json(atual),
    [`POST ${M}/publicar`]: () => problema(409, 'CONFLITO_DE_VERSAO', 'Alterado por outra pessoa'),
  });
  abrir(`/modelos/${ID}`);
  await userEvent.click(await screen.findByRole('button', { name: 'Publicar' }));
  atual = modelo({ versao: 4, descricao: 'Mudou' });
  const confirmar = within(screen.getByRole('dialog')).getByRole('button', { name: 'Publicar' });
  await userEvent.click(confirmar);
  expect(await screen.findByText('Mudou')).toBeInTheDocument();
  await userEvent.click(confirmar);
  await waitFor(() =>
    expect(chamadas.filter((c) => c.rota.endsWith('publicar')).map((c) => c.corpo)).toEqual([
      { versao: 3 },
      { versao: 3 },
    ]),
  );
});

test('editor acrescenta e remove critérios, e envia destinos vazios como não definidos', async () => {
  const chamadas = simularApi({
    ...perfil('ADMINISTRADOR'),
    [`GET ${M}`]: () => json(modelo()),
    [`PATCH ${M}`]: () => json(modelo({ versao: 4 })),
  });
  abrir(`/modelos/${ID}/editar`);
  const grupo = (nome: string) => within(screen.getByRole('group', { name: nome }));
  await screen.findByRole('group', { name: 'DC5' });
  expect(grupo('DC5').getByLabelText('Se sim')).toHaveValue('DC6');
  expect(grupo('DC6').getByLabelText('Se não')).toHaveValue('');

  // O código segue o maior já usado.
  await userEvent.click(screen.getByRole('button', { name: 'Adicionar critério' }));
  await waitFor(() => expect(grupo('DC7').getByLabelText('Dimensão')).toHaveFocus());
  await userEvent.click(screen.getByRole('button', { name: 'Salvar rascunho' }));
  await waitFor(() => expect(grupo('DC7').getByLabelText('Pergunta')).toBeInvalid());
  await userEvent.type(grupo('DC7').getByLabelText('Dimensão'), 'Custo');
  await userEvent.type(grupo('DC7').getByLabelText('Pergunta'), 'Cabe no orçamento?');
  await userEvent.selectOptions(grupo('DC7').getByLabelText('Se sim'), 'Rehost');
  await userEvent.selectOptions(grupo('DC5').getByLabelText('Se não'), 'DC7 · Custo');

  await userEvent.click(screen.getByRole('button', { name: 'Remover DC6' }));
  expect(screen.queryByRole('group', { name: 'DC6' })).not.toBeInTheDocument();
  expect(grupo('DC5').getByLabelText('Se sim')).toHaveValue('');
  expect(screen.getByRole('heading', { name: 'Critérios' })).toHaveFocus();
  expect(grupo('DC7').getByLabelText('Se sim')).toHaveValue('REHOST');

  await userEvent.click(screen.getByRole('button', { name: 'Salvar rascunho' }));
  expect(await screen.findByText('Alterações salvas.')).toBeInTheDocument();
  expect(chamadas.find((c) => c.rota.startsWith('PATCH'))?.corpo).toEqual({
    versao: 3,
    identificador: 'v-2',
    descricao: 'Ajuste',
    arvore: {
      inicial: 'DC5',
      criterios: [
        criterio('DC5', null, 'DC7'),
        {
          codigo: 'DC7',
          dimensao: 'Custo',
          pergunta: 'Cabe no orçamento?',
          sim: 'REHOST',
          nao: null,
        },
      ],
    },
  });
});

test('conflito preserva o digitado até carregar os dados atuais, e a recusa chega ao campo', async () => {
  let atual = modelo();
  let codigo = 'CONFLITO_DE_VERSAO';
  simularApi({
    ...perfil('ADMINISTRADOR'),
    [`GET ${M}`]: () => json(atual),
    [`PATCH ${M}`]: () =>
      codigo === 'CONFLITO_DE_VERSAO'
        ? problema(409, codigo, 'O registro foi alterado por outra pessoa')
        : problema(
            400,
            codigo,
            codigo,
            {},
            {
              camposInvalidos: [{ campo: 'arvore.criterios[1].pergunta', mensagem: 'está ruim' }],
            },
          ),
  });
  abrir(`/modelos/${ID}/editar`);
  const descricao = await screen.findByLabelText('Descrição');
  await userEvent.type(descricao, ' meu');
  atual = modelo({ versao: 4, descricao: 'De outra pessoa' });
  await userEvent.click(screen.getByRole('button', { name: 'Salvar rascunho' }));
  expect(await screen.findByRole('alert')).toHaveTextContent('alterado por outra pessoa');
  expect(descricao).toHaveValue('Ajuste meu');
  await userEvent.click(screen.getByRole('button', { name: /carregar dados atuais/ }));
  await waitFor(() => expect(screen.getByLabelText('Descrição')).toHaveValue('De outra pessoa'));

  codigo = 'DADOS_INVALIDOS';
  await userEvent.click(screen.getByRole('button', { name: 'Salvar rascunho' }));
  const dc6 = within(screen.getByRole('group', { name: 'DC6' }));
  await waitFor(() =>
    expect(dc6.getByLabelText('Pergunta')).toHaveAccessibleDescription('Está ruim.'),
  );
});

test('modelo publicado não abre o editor; inexistente tem mensagem própria', async () => {
  let existe = true;
  simularApi({
    ...perfil('ADMINISTRADOR'),
    [`GET ${M}`]: () => (existe ? json(publicado()) : problema(404, 'NAO_ENCONTRADO')),
  });
  abrir(`/modelos/${ID}/editar`);
  expect(await screen.findByText('Modelo publicado não pode ser alterado')).toBeInTheDocument();
  expect(screen.queryByRole('button', { name: 'Salvar rascunho' })).not.toBeInTheDocument();
  existe = false;
  abrir(`/modelos/${ID}`);
  expect(await screen.findByText('Modelo não encontrado')).toBeInTheDocument();
});
