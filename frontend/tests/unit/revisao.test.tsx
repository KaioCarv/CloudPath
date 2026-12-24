import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { expect, test, vi } from 'vitest';
import { abrir, json, problema, sessao, simularApi } from './suporte';

const ID = '00000000-0000-4000-8000-000000000401';
const OUTRA = '00000000-0000-4000-8000-000000000402';
const SISTEMA = '00000000-0000-4000-8000-000000000101';
const WER = '00000000-0000-4000-8000-202500000001';
const A = `/api/avaliacoes/${ID}`;
const INSTANTE = '2026-12-24T12:00:00Z';
const pessoa = (nome: string) => ({ id: SISTEMA, nome });

const ativo = {
  nome: 'Folha',
  descricao: 'Dado sintético',
  arquitetura: null,
  ambiente: 'PRODUCAO',
  criticidade: 'ALTA',
  tecnologias: [
    { tipo: 'Linguagem', nome: 'Java', versaoTecnologia: '8', evidencia: 'Repositório' },
  ],
  dependencias: [],
  dependentes: [
    {
      sistemaId: OUTRA,
      nome: 'Portal',
      tipo: 'API',
      criticidade: 'MEDIA',
      descricao: 'Consulta diária',
    },
  ],
};
const resposta = (criterio: string, valor: string) => ({
  criterio,
  dimensao: `Dimensão ${criterio}`,
  pergunta: `Pergunta ${criterio}?`,
  resposta: valor,
  justificativa: null,
  evidencia: null,
  respondidaEm: INSTANTE,
});
const avaliacao = (extra: object = {}, estrategia = 'REPLATFORM') => ({
  id: ID,
  sistema: { id: SISTEMA, nome: 'Folha', excluido: false },
  modelo: { id: WER, identificador: 'WER-2025-v1' },
  autor: { id: OUTRA, nome: 'Autoria' },
  status: 'CONCLUIDA',
  criadaEm: INSTANTE,
  atualizadaEm: INSTANTE,
  concluidaEm: INSTANTE,
  versao: 3,
  editavel: false,
  ativo,
  ativoAlterado: false,
  resultado: {
    estrategia,
    caminho: [resposta('DC5', 'SIM'), resposta('DC2', 'NAO')],
    proximo: null,
  },
  restricao: { conhecida: 'NAO', descricao: null },
  recomendacao: { estrategia, justificativa: 'Texto do modelo.', criadaEm: INSTANTE },
  ...extra,
});
const item = (tipo: string, exigido = false, ...registros: string[]) => ({
  tipo,
  exigido,
  registros: registros.map((descricao, i) => ({
    descricao,
    evidencia: null,
    responsavel: pessoa('Analista'),
    registradoEm: `2026-12-24T1${9 - i}:00:00Z`,
  })),
});
const aprovacao = (extra: object = {}) => ({
  situacao: 'AGUARDANDO_REVISAO',
  versao: 0,
  podeRevisar: true,
  preRequisitos: [
    item('ANALISE_RESTRICAO'),
    item('PLANO_DESATIVACAO'),
    item('VERIFICACAO_DEPENDENCIAS'),
  ],
  revisoes: [],
  ...extra,
});
const revisao = (numero: number, extra: object = {}) => ({
  numero,
  decisao: 'CONFIRMA',
  estrategiaAlternativa: null,
  motivo: null,
  gestor: pessoa('Gestão'),
  revisadaEm: INSTANTE,
  ...extra,
});
const perfil = (nome: string) => ({ 'GET /api/auth/me': () => json(sessao(nome)) });
const bloco = (nome: string) => screen.findByRole('region', { name: nome });

test('T11: divergir exige estratégia e motivo, e a recomendação continua à vista', async () => {
  let atual = aprovacao();
  const chamadas = simularApi({
    ...perfil('GESTOR'),
    [`GET ${A}`]: () => json(avaliacao()),
    [`GET ${A}/revisoes`]: () => json(atual),
    [`POST ${A}/revisoes`]: () => {
      atual = aprovacao({
        situacao: 'DIVERGENTE',
        versao: 1,
        revisoes: [
          revisao(1, { decisao: 'DIVERGE', estrategiaAlternativa: 'REHOST', motivo: 'Prazo' }),
        ],
      });
      return json(atual, 201);
    },
  });
  abrir(`/avaliacoes/${ID}`);
  const revisoes = await bloco('Revisão do gestor');
  expect(revisoes).toHaveTextContent('Aguardando revisão');
  await userEvent.click(within(revisoes).getByRole('button', { name: 'Registrar revisão' }));
  const dialogo = screen.getByRole('dialog', { name: 'Registrar revisão' });
  const enviar = within(dialogo).getByRole('button', { name: 'Registrar revisão' });
  await userEvent.click(enviar);
  expect(await within(dialogo).findByText('Escolha se confirma ou diverge.')).toBeInTheDocument();
  await userEvent.click(within(dialogo).getByRole('radio', { name: 'Divergir' }));
  await userEvent.click(enviar);
  expect(await within(dialogo).findByText(/Explique por que diverge/)).toBeInTheDocument();
  const estrategia = within(dialogo).getByLabelText('Estratégia aprovada');
  expect(within(estrategia).queryByRole('option', { name: 'Replatform' })).not.toBeInTheDocument();
  await userEvent.selectOptions(estrategia, 'Rehost');
  await userEvent.type(within(dialogo).getByLabelText('Motivo'), ' Prazo ');
  await userEvent.click(enviar);

  await waitFor(() => expect(revisoes).toHaveTextContent('Divergiu e aprovou Rehost'));
  expect(revisoes).toHaveTextContent(/Gestor divergiu.*Motivo: Prazo.*Gestão/);
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  expect(await bloco('Recomendação do modelo')).toHaveTextContent('Replatform');
  expect(chamadas.find((c) => c.rota.startsWith('POST'))?.corpo).toEqual({
    versao: 0,
    decisao: 'DIVERGE',
    estrategiaAlternativa: 'REHOST',
    motivo: 'Prazo',
  });
});

test('RN07: recusa por pendência lista o que falta e mantém o formulário', async () => {
  simularApi({
    ...perfil('GESTOR'),
    [`GET ${A}`]: () => json(avaliacao()),
    [`GET ${A}/revisoes`]: () => json(aprovacao()),
    [`POST ${A}/revisoes`]: () =>
      problema(
        409,
        'PRE_REQUISITO_PENDENTE',
        'Há pré-requisito pendente',
        {},
        {
          pendencias: ['PLANO_DESATIVACAO', 'VERIFICACAO_DEPENDENCIAS'],
        },
      ),
  });
  abrir(`/avaliacoes/${ID}`);
  await userEvent.click(await screen.findByRole('button', { name: 'Registrar revisão' }));
  const dialogo = screen.getByRole('dialog');
  await userEvent.click(within(dialogo).getByRole('radio', { name: 'Divergir' }));
  await userEvent.selectOptions(within(dialogo).getByLabelText('Estratégia aprovada'), 'Retire');
  expect(within(dialogo).getByText(/Aprovar Retire exige/)).toBeInTheDocument();
  await userEvent.type(within(dialogo).getByLabelText('Motivo'), 'Sem uso');
  await userEvent.click(within(dialogo).getByRole('button', { name: 'Registrar revisão' }));
  const pendencias = await within(dialogo).findByRole('list', { name: 'Pré-requisitos pendentes' });
  expect(pendencias).toHaveTextContent('Plano de desativaçãoVerificação das dependências');
  expect(within(dialogo).getByLabelText('Motivo')).toHaveValue('Sem uso');
});

test('RN06: restrição declarada aparece bloqueada até o gestor registrar a análise', async () => {
  let atual = aprovacao({
    situacao: 'BLOQUEADA',
    preRequisitos: [
      item('ANALISE_RESTRICAO', true),
      item('PLANO_DESATIVACAO'),
      item('VERIFICACAO_DEPENDENCIAS'),
    ],
  });
  const chamadas = simularApi({
    ...perfil('GESTOR'),
    [`GET ${A}`]: () =>
      json(avaliacao({ restricao: { conhecida: 'SIM', descricao: 'Contrato até 2028' } })),
    [`GET ${A}/revisoes`]: () => json(atual),
    [`POST ${A}/pre-requisitos/analise-restricao`]: () => {
      atual = aprovacao({ preRequisitos: [item('ANALISE_RESTRICAO', true, 'Permitido')] });
      return json(atual, 201);
    },
  });
  abrir(`/avaliacoes/${ID}`);
  const revisoes = await bloco('Revisão do gestor');
  expect(revisoes).toHaveTextContent(/Bloqueada.*falta registrar: análise da restrição/);
  const requisitos = await bloco('Pré-requisitos da aprovação');
  expect(requisitos).toHaveTextContent('Contrato até 2028');
  // O gestor não registra o que cabe ao analista.
  expect(within(requisitos).getAllByRole('button')).toHaveLength(1);
  await userEvent.click(
    within(requisitos).getByRole('button', { name: 'Registrar: Análise da restrição' }),
  );
  const dialogo = screen.getByRole('dialog', { name: 'Análise da restrição' });
  await userEvent.click(within(dialogo).getByRole('button', { name: 'Registrar' }));
  expect(await within(dialogo).findByText('Preencha este campo.')).toBeInTheDocument();
  await userEvent.type(within(dialogo).getByLabelText('Parecer'), 'Permitido');
  await userEvent.click(within(dialogo).getByRole('button', { name: 'Registrar' }));
  await waitFor(() => expect(revisoes).toHaveTextContent('Aguardando revisão'));
  expect(requisitos).toHaveTextContent(/Registrado.*Permitido.*Analista/);
  expect(chamadas.find((c) => c.rota.startsWith('POST'))?.corpo).toEqual({
    descricao: 'Permitido',
    evidencia: '',
  });
});

test('T19: o autor não vê ação de revisar, e o analista registra só o que lhe cabe', async () => {
  simularApi({
    'GET /api/auth/me': () => json(sessao('ANALISTA', 'GESTOR')),
    [`GET ${A}`]: () => json(avaliacao({ autor: { id: sessao().id, nome: 'Pessoa Exemplo' } })),
    [`GET ${A}/revisoes`]: () =>
      json(
        aprovacao({
          podeRevisar: false,
          preRequisitos: [
            item('ANALISE_RESTRICAO'),
            item('PLANO_DESATIVACAO', false, 'Plano novo', 'Plano antigo'),
            item('VERIFICACAO_DEPENDENCIAS'),
          ],
        }),
      ),
  });
  abrir(`/avaliacoes/${ID}`);
  expect(await screen.findByText(/A revisão cabe a outro gestor/)).toBeInTheDocument();
  expect(screen.queryByRole('button', { name: 'Registrar revisão' })).not.toBeInTheDocument();
  expect(screen.queryByRole('button', { name: /Análise da restrição/ })).not.toBeInTheDocument();
  expect(screen.getByText('Registros anteriores (1)')).toBeInTheDocument();
  await userEvent.click(screen.getByRole('button', { name: 'Atualizar: Plano de desativação' }));
  expect(screen.getByLabelText('Plano')).toHaveValue('Plano novo');
  await userEvent.click(screen.getByRole('button', { name: 'Cancelar' }));
  await userEvent.click(
    screen.getByRole('button', { name: 'Registrar: Verificação das dependências' }),
  );
  expect(screen.getByRole('dialog')).toHaveTextContent(/dependiam deste sistema:Portal \(API\)/);
});

test('D3: restrição não verificada e avaliação sem declaração geram aviso', async () => {
  let restricao: object | null = { conhecida: 'NAO_VERIFICADA', descricao: null };
  simularApi({
    ...perfil('ADMINISTRADOR'),
    [`GET ${A}`]: () => json(avaliacao({ restricao })),
    [`GET ${A}/revisoes`]: () => json(aprovacao({ podeRevisar: false })),
  });
  abrir(`/avaliacoes/${ID}`);
  expect(await screen.findByText(/não verificou se há restrição/)).toHaveTextContent(
    'Isso não bloqueia a aprovação',
  );
  expect(screen.queryByRole('button', { name: /Registrar/ })).not.toBeInTheDocument();
  restricao = null;
  abrir(`/avaliacoes/${ID}`);
  expect(await screen.findByText(/antes de existir a declaração/)).toBeInTheDocument();
});

test('nova revisão mostra qual vale; conflito é explicado', async () => {
  const chamadas = simularApi({
    ...perfil('GESTOR'),
    [`GET ${A}`]: () => json(avaliacao()),
    [`GET ${A}/revisoes`]: () =>
      json(
        aprovacao({
          situacao: 'CONFIRMADA',
          versao: 2,
          revisoes: [
            revisao(2),
            revisao(1, { decisao: 'DIVERGE', estrategiaAlternativa: 'RETAIN', motivo: 'M' }),
          ],
        }),
      ),
    [`POST ${A}/revisoes`]: () => problema(409, 'CONFLITO_DE_VERSAO'),
  });
  abrir(`/avaliacoes/${ID}`);
  const itens = within(await bloco('Revisão do gestor')).getAllByRole('listitem');
  expect(itens.map((i) => i.textContent)).toEqual([
    expect.stringMatching(/Revisão 2 · vigente.*Confirmou Replatform/),
    expect.stringMatching(/Revisão 1 · substituída.*Divergiu e aprovou Retain/),
  ]);
  await userEvent.click(screen.getByRole('button', { name: 'Registrar nova revisão' }));
  await userEvent.click(screen.getByRole('radio', { name: 'Confirmar Replatform' }));
  await userEvent.click(screen.getByRole('button', { name: 'Registrar revisão' }));
  expect(await screen.findByRole('alert')).toHaveTextContent('Outra revisão foi registrada');
  expect(chamadas.find((c) => c.rota.startsWith('POST'))?.corpo).toMatchObject({ versao: 2 });
});

test('RF13: relatório reúne ativo, versão, respostas, caminho e revisão, e baixa o JSON', async () => {
  const relatorio = {
    emitidoEm: INSTANTE,
    avaliacao: avaliacao(),
    aprovacao: aprovacao({
      situacao: 'CONFIRMADA',
      versao: 1,
      preRequisitos: [item('PLANO_DESATIVACAO', false, 'Plano B', 'Plano A')],
      revisoes: [revisao(1)],
    }),
    campoSoDaApi: true,
  };
  simularApi({ ...perfil('ADMINISTRADOR'), [`GET ${A}/relatorio`]: () => json(relatorio) });
  const imprimir = vi.fn();
  vi.stubGlobal('print', imprimir);
  const blobs: Blob[] = [];
  vi.stubGlobal(
    'URL',
    Object.assign(URL, {
      createObjectURL: (b: Blob) => {
        blobs.push(b);
        return 'blob:x';
      },
      revokeObjectURL: () => undefined,
    }),
  );
  const clique = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => undefined);
  abrir(`/avaliacoes/${ID}/relatorio`);
  expect(await bloco('Recomendação do modelo')).toHaveTextContent('Replatform');
  expect(await bloco('Revisão do gestor')).toHaveTextContent('Confirmou Replatform');
  expect(await bloco('Restrições e pré-requisitos')).toHaveTextContent(
    /Plano B.*Registros anteriores.*Plano A/,
  );
  expect(await bloco('Respostas do caminho')).toHaveTextContent(/DC5.*Sim.*DC2.*Não/);
  expect(await bloco('Sistema na data da conclusão')).toHaveTextContent(
    /Java 8\. Evidência: Repositório.*Nenhuma registrada.*Portal: API, criticidade média/,
  );
  await userEvent.click(screen.getByRole('button', { name: 'Imprimir ou salvar em PDF' }));
  expect(imprimir).toHaveBeenCalledOnce();
  await userEvent.click(screen.getByRole('button', { name: 'Baixar JSON' }));
  await waitFor(() => expect(clique).toHaveBeenCalledOnce());
  expect(JSON.parse(await (blobs[0] as Blob).text())).toEqual(relatorio);
});

test('relatório de rascunho ou inexistente explica por que não há conteúdo', async () => {
  let resposta = () => problema(409, 'AVALIACAO_NAO_CONCLUIDA');
  simularApi({ ...perfil('GESTOR'), [`GET ${A}/relatorio`]: () => resposta() });
  abrir(`/avaliacoes/${ID}/relatorio`);
  expect(await screen.findByText('A avaliação ainda não foi concluída')).toBeInTheDocument();
  resposta = () => problema(404, 'NAO_ENCONTRADO');
  abrir(`/avaliacoes/${ID}/comparar`);
  expect(await screen.findByText('Avaliação não encontrada')).toBeInTheDocument();
});

test('RF11: compara com outra avaliação do mesmo sistema e aponta as diferenças em texto', async () => {
  const B = `/api/avaliacoes/${OUTRA}`;
  const outra = avaliacao(
    {
      id: OUTRA,
      resultado: {
        estrategia: 'RETAIN',
        caminho: [resposta('DC5', 'NAO'), resposta('DC7', 'NAO')],
        proximo: null,
      },
      ativo: { ...ativo, criticidade: 'BAIXA' },
    },
    'RETAIN',
  );
  const resumo = (a: object) => ({ ...a, situacao: 'REVISADA' });
  let itens = [resumo(avaliacao()), resumo(outra)];
  simularApi({
    ...perfil('GESTOR'),
    [`GET ${A}/relatorio`]: () =>
      json({
        emitidoEm: INSTANTE,
        avaliacao: avaliacao(),
        aprovacao: aprovacao({ situacao: 'CONFIRMADA', revisoes: [revisao(1)] }),
      }),
    [`GET ${B}/relatorio`]: () =>
      json({ emitidoEm: INSTANTE, avaliacao: outra, aprovacao: aprovacao() }),
    [`GET /api/avaliacoes?sistemaId=${SISTEMA}&status=CONCLUIDA&page=0&size=100`]: () =>
      json({ itens, pagina: 0, tamanho: 100, totalItens: itens.length, totalPaginas: 1 }),
  });
  // Avaliação que não é deste sistema, informada no endereço, é ignorada.
  abrir(`/avaliacoes/${ID}/comparar?com=${WER}`);
  const linha = async (nome: RegExp) =>
    (await screen.findByRole('row', { name: nome })).textContent;
  expect(await linha(/^Recomendação do modelo/)).toMatch(/Diferente.*ReplatformRetain$/);
  expect(await linha(/^Estratégia aprovada/)).toMatch(/Diferente.*ReplatformAguardando revisão$/);
  expect(await linha(/^Modelo de decisão/)).toMatch(/Igual/);
  expect(await linha(/^DC5/)).toMatch(/Diferente.*SimNão$/);
  expect(await linha(/^DC2/)).toMatch(/Diferente.*NãoFora do caminho$/);
  expect(await linha(/^DC7/)).toMatch(/Diferente.*Fora do caminhoNão$/);
  expect(await linha(/^Criticidade/)).toMatch(/Diferente.*AltaBaixa$/);
  expect(await linha(/^Tecnologias/)).toMatch(/Igual/);

  itens = [resumo(avaliacao())];
  abrir(`/avaliacoes/${ID}/comparar`);
  expect(await screen.findByText('Não há com o que comparar')).toBeInTheDocument();
});
