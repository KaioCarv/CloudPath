import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { expect, test } from 'vitest';
import { abrir, json, problema, sessao, simularApi } from './suporte';

const ID = '00000000-0000-4000-8000-000000000401';
const SISTEMA = '00000000-0000-4000-8000-000000000101';
const WER = '00000000-0000-4000-8000-202500000001';
const A = `/api/avaliacoes/${ID}`;
const INSTANTE = '2026-12-24T12:00:00Z';

const criterio = (codigo: string) => ({
  criterio: codigo,
  dimensao: `Dimensão ${codigo}`,
  pergunta: `Pergunta ${codigo}?`,
});
const respondido = (codigo: string, resposta: string, extra: object = {}) => ({
  ...criterio(codigo),
  resposta,
  justificativa: null,
  evidencia: null,
  respondidaEm: INSTANTE,
  ...extra,
});
const proximo = (codigo: string, registro: object | null = null) => ({
  ...criterio(codigo),
  registro: registro && {
    justificativa: null,
    evidencia: null,
    respondidaEm: INSTANTE,
    invalidada: false,
    ...registro,
  },
});
const resumo = {
  id: ID,
  sistema: { id: SISTEMA, nome: 'Folha', excluido: false },
  modelo: { id: WER, identificador: 'WER-2025-v1' },
  autor: { id: sessao().id, nome: 'Pessoa Exemplo' },
  status: 'RASCUNHO',
  situacao: 'EM_RASCUNHO',
  criadaEm: INSTANTE,
  atualizadaEm: INSTANTE,
  concluidaEm: null,
};
const ativo = {
  nome: 'Folha',
  descricao: 'D',
  arquitetura: null,
  ambiente: 'PRODUCAO',
  criticidade: 'ALTA',
  tecnologias: [],
  dependencias: [],
  dependentes: [],
};
type Resultado = { estrategia?: string; caminho?: unknown[]; proximo?: unknown };
const avaliacao = (resultado: Resultado, extra: object = {}) => ({
  ...resumo,
  versao: 0,
  editavel: true,
  ativo,
  ativoAlterado: false,
  restricao: null,
  resultado: { estrategia: null, caminho: [], proximo: null, ...resultado },
  recomendacao: null,
  ...extra,
});
const pagina = (...itens: unknown[]) =>
  json({ itens, pagina: 0, tamanho: 20, totalItens: itens.length, totalPaginas: 1 });
const perfil = (nome: string) => ({ 'GET /api/auth/me': () => json(sessao(nome)) });

/** Servidor que devolve a avaliação atual e a troca pela seguinte a cada gravação. */
function servidor(estados: object[], gravacoes: string[]) {
  let atual = 0;
  const gravar = () => json(estados[++atual]);
  return {
    [`GET ${A}`]: () => json(estados[atual]),
    ...Object.fromEntries(gravacoes.map((g) => [g, gravar])),
  };
}

test('RF07: responde, leva o foco à próxima pergunta e mostra o caminho', async () => {
  const chamadas = simularApi({
    ...perfil('ANALISTA'),
    ...servidor(
      [
        avaliacao({ proximo: proximo('DC5') }),
        avaliacao({ caminho: [respondido('DC5', 'SIM')], proximo: proximo('DC2') }, { versao: 1 }),
      ],
      [`PUT ${A}/respostas/DC5`],
    ),
  });
  abrir(`/avaliacoes/${ID}`);
  expect(await screen.findByRole('group', { name: 'Pergunta DC5?' })).toBeInTheDocument();
  expect(screen.getByText('0 critérios respondidos')).toBeInTheDocument();
  expect(screen.queryByText(/%/)).not.toBeInTheDocument();

  // Nada vem escolhido, e enviar assim é recusado sem chamar o servidor.
  await userEvent.click(screen.getByRole('button', { name: 'Continuar' }));
  expect(await screen.findByText(/Escolha uma resposta/)).toBeInTheDocument();
  await userEvent.click(screen.getByRole('radio', { name: 'Sim' }));
  await userEvent.type(screen.getByLabelText(/Justificativa/), ' Usa contêineres ');
  await userEvent.click(screen.getByRole('button', { name: 'Continuar' }));

  expect(await screen.findByRole('group', { name: 'Pergunta DC2?' })).toBeInTheDocument();
  expect(screen.getByRole('heading', { name: 'DC2 · Dimensão DC2' })).toHaveFocus();
  expect(screen.getByText('1 critério respondido')).toBeInTheDocument();
  expect(screen.getByRole('radio', { name: 'Sim' })).not.toBeChecked();
  expect(screen.getByLabelText(/Justificativa/)).toHaveValue('');
  const envios = chamadas.filter((c) => c.rota.startsWith('PUT'));
  expect(envios.map((c) => c.corpo)).toEqual([
    { versao: 0, valor: 'SIM', justificativa: 'Usa contêineres', evidencia: '' },
  ]);
});

test('T08: Desconhecido fica pendente, sem recomendação nem conclusão', async () => {
  simularApi({
    ...perfil('ANALISTA'),
    ...servidor(
      [
        avaliacao({ proximo: proximo('DC5') }),
        avaliacao({ proximo: proximo('DC5', { valor: 'DESCONHECIDO' }) }, { versao: 1 }),
      ],
      [`PUT ${A}/respostas/DC5`],
    ),
  });
  abrir(`/avaliacoes/${ID}`);
  await userEvent.click(await screen.findByRole('radio', { name: 'Desconhecido' }));
  await userEvent.click(screen.getByRole('button', { name: 'Continuar' }));
  expect(await screen.findByText(/DC5 está como “Desconhecido”/)).toBeInTheDocument();
  expect(screen.getByRole('radio', { name: 'Desconhecido' })).toBeChecked();
  expect(screen.getByRole('radio', { name: 'Não' })).not.toBeChecked();
  expect(screen.queryByRole('button', { name: 'Concluir avaliação' })).not.toBeInTheDocument();
});

test('T09: alterar avisa o que deixa de valer e a resposta antiga não volta sozinha', async () => {
  const chamadas = simularApi({
    ...perfil('ANALISTA'),
    ...servidor(
      [
        avaliacao({
          caminho: [respondido('DC5', 'SIM'), respondido('DC2', 'NAO')],
          proximo: proximo('DC12'),
        }),
        avaliacao(
          {
            caminho: [respondido('DC5', 'NAO')],
            proximo: proximo('DC2', { valor: 'NAO', evidencia: 'Diagrama', invalidada: true }),
          },
          { versao: 1 },
        ),
      ],
      [`PUT ${A}/respostas/DC5`],
    ),
  });
  abrir(`/avaliacoes/${ID}`);
  await userEvent.click(await screen.findByRole('button', { name: 'Alterar DC5' }));
  expect(screen.getByRole('heading', { name: 'DC5 · Dimensão DC5' })).toHaveFocus();
  expect(screen.getByRole('radio', { name: 'Sim' })).toBeChecked();
  expect(screen.queryByText(/deixará de valer/)).not.toBeInTheDocument();
  await userEvent.click(screen.getByRole('radio', { name: 'Não' }));
  expect(screen.getByText(/A resposta a DC2 deixará de valer/)).toBeInTheDocument();

  // Cancelar volta ao critério pendente sem gravar.
  await userEvent.click(screen.getByRole('button', { name: 'Cancelar' }));
  expect(await screen.findByRole('group', { name: 'Pergunta DC12?' })).toBeInTheDocument();
  expect(chamadas.some((c) => c.rota.startsWith('PUT'))).toBe(false);

  await userEvent.click(screen.getByRole('button', { name: 'Alterar DC5' }));
  await userEvent.click(screen.getByRole('radio', { name: 'Não' }));
  await userEvent.click(screen.getByRole('button', { name: 'Salvar alteração' }));
  expect(await screen.findByText(/a resposta aqui era “Não”/)).toBeInTheDocument();
  expect(screen.getByRole('radio', { name: 'Não' })).not.toBeChecked();
  expect(screen.getByLabelText(/Evidência/)).toHaveValue('Diagrama');
});

test('RF10: caminho completo, confirmação e recomendação do modelo', async () => {
  const caminho = [
    respondido('DC5', 'SIM', { justificativa: 'Usa contêineres', evidencia: 'Documento 1' }),
    respondido('DC2', 'NAO'),
  ];
  const chamadas = simularApi({
    ...perfil('ANALISTA'),
    ...servidor(
      [
        avaliacao({ caminho, estrategia: 'REPLATFORM' }, { versao: 2 }),
        avaliacao(
          { caminho, estrategia: 'REPLATFORM' },
          {
            versao: 3,
            status: 'CONCLUIDA',
            editavel: false,
            concluidaEm: INSTANTE,
            recomendacao: {
              estrategia: 'REPLATFORM',
              justificativa: 'No modelo WER-2025-v1, as respostas levam a Replatform.',
              criadaEm: INSTANTE,
            },
          },
        ),
      ],
      [`POST ${A}/concluir`],
    ),
    [`GET ${A}/revisoes`]: () =>
      json({
        situacao: 'AGUARDANDO_REVISAO',
        versao: 0,
        podeRevisar: false,
        preRequisitos: [],
        revisoes: [],
      }),
  });
  abrir(`/avaliacoes/${ID}`);
  const previa = await screen.findByRole('region', { name: /Caminho completo/ });
  expect(previa).toHaveTextContent('Replatform');
  expect(screen.queryByRole('region', { name: 'Recomendação do modelo' })).not.toBeInTheDocument();
  // D3: sem declarar, ou sem descrever a restrição conhecida, não há confirmação.
  const concluir = screen.getByRole('button', { name: 'Concluir avaliação' });
  await userEvent.click(concluir);
  expect(await screen.findByText(/Escolha uma opção/)).toBeInTheDocument();
  await userEvent.click(screen.getByRole('radio', { name: 'Sim' }));
  await userEvent.click(concluir);
  expect(await screen.findByText(/Descreva a restrição/)).toBeInTheDocument();
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  await userEvent.type(screen.getByLabelText('Qual é a restrição'), 'Contrato');
  await userEvent.click(screen.getByRole('radio', { name: 'Não verificada' }));
  await userEvent.click(concluir);
  await userEvent.click(
    within(await screen.findByRole('dialog')).getByRole('button', { name: 'Concluir' }),
  );
  const bloco = await screen.findByRole('region', { name: 'Recomendação do modelo' });
  expect(bloco).toHaveTextContent(/Replatform.*Adaptar plataforma.*WER-2025-v1.*não é uma decisão/);
  expect(within(bloco).getByRole('heading')).toHaveFocus();
  const respostas = screen.getByRole('region', { name: 'Respostas do caminho' });
  expect(respostas).toHaveTextContent(/Usa contêineres.*Documento 1/);
  expect(screen.queryByRole('button', { name: /Alterar|Concluir/ })).not.toBeInTheDocument();
  expect(chamadas.find((c) => c.rota.startsWith('POST'))?.corpo).toEqual({
    versao: 2,
    restricaoConhecida: 'NAO_VERIFICADA',
    restricaoDescricao: '',
  });
});

test('conflito de versão mostra os dados atuais e mantém o texto digitado', async () => {
  let versao = 0;
  const chamadas = simularApi({
    ...perfil('ANALISTA'),
    [`GET ${A}`]: () => json(avaliacao({ proximo: proximo('DC5') }, { versao })),
    [`PUT ${A}/respostas/DC5`]: () => {
      versao = 7;
      return problema(409, 'CONFLITO_DE_VERSAO');
    },
  });
  abrir(`/avaliacoes/${ID}`);
  await userEvent.click(await screen.findByRole('radio', { name: 'Sim' }));
  await userEvent.type(screen.getByLabelText(/Justificativa/), 'Texto');
  await userEvent.click(screen.getByRole('button', { name: 'Continuar' }));
  expect(await screen.findByRole('alert')).toHaveTextContent('mudou em outra janela');
  expect(screen.getByLabelText(/Justificativa/)).toHaveValue('Texto');
  await waitFor(() =>
    expect(chamadas.filter((c) => c.rota === `GET ${A}`).length).toBeGreaterThan(1),
  );
  await userEvent.click(screen.getByRole('button', { name: 'Continuar' }));
  await waitFor(() =>
    expect(chamadas.filter((c) => c.rota.startsWith('PUT')).map((c) => c.corpo)).toMatchObject([
      { versao: 0 },
      { versao: 7 },
    ]),
  );
});

test('recusa de um campo pelo servidor aparece no campo', async () => {
  simularApi({
    ...perfil('ANALISTA'),
    [`GET ${A}`]: () => json(avaliacao({ proximo: proximo('DC5') })),
    [`PUT ${A}/respostas/DC5`]: () =>
      problema(
        400,
        'DADOS_INVALIDOS',
        'Dados inválidos',
        {},
        {
          camposInvalidos: [{ campo: 'evidencia', mensagem: 'contém caracteres não permitidos' }],
        },
      ),
  });
  abrir(`/avaliacoes/${ID}`);
  await userEvent.click(await screen.findByRole('radio', { name: 'Não' }));
  await userEvent.click(screen.getByRole('button', { name: 'Continuar' }));
  expect(await screen.findByText('Contém caracteres não permitidos.')).toBeInTheDocument();
  expect(screen.getByLabelText(/Evidência/)).toBeInvalid();
});

test('salvar e sair grava antes de voltar à lista; sem mudanças, apenas sai', async () => {
  const chamadas = simularApi({
    ...perfil('ANALISTA'),
    'GET /api/avaliacoes?page=0&size=20': () => pagina(resumo),
    ...servidor(
      [
        avaliacao({ proximo: proximo('DC5') }),
        avaliacao({ caminho: [respondido('DC5', 'NAO')], proximo: proximo('DC7') }, { versao: 1 }),
      ],
      [`PUT ${A}/respostas/DC5`],
    ),
  });
  const router = abrir(`/avaliacoes/${ID}`);
  await userEvent.click(await screen.findByRole('radio', { name: 'Não' }));
  await userEvent.click(screen.getByRole('button', { name: 'Salvar e sair' }));
  await screen.findByRole('heading', { name: 'Avaliações' });
  const gravacoes = () => chamadas.filter((c) => c.rota.startsWith('PUT')).length;
  expect(gravacoes()).toBe(1);
  await userEvent.click(await screen.findByRole('link', { name: 'Folha' }));
  await userEvent.click(await screen.findByRole('button', { name: 'Voltar às avaliações' }));
  await waitFor(() => expect(router.state.location.pathname).toBe('/avaliacoes'));
  expect(gravacoes()).toBe(1);
});

test('D4: quem não é o autor só consulta', async () => {
  simularApi({
    ...perfil('GESTOR'),
    [`GET ${A}`]: () =>
      json(
        avaliacao(
          { caminho: [respondido('DC5', 'SIM')], proximo: proximo('DC2') },
          { editavel: false, autor: { id: SISTEMA, nome: 'Autora' } },
        ),
      ),
  });
  abrir(`/avaliacoes/${ID}`);
  expect(await screen.findByText(/Só Autora pode responder/)).toHaveTextContent(
    'Critério pendente: DC2, Dimensão DC2.',
  );
  expect(screen.queryByRole('radio')).not.toBeInTheDocument();
  expect(screen.queryByRole('button', { name: /Alterar|Concluir/ })).not.toBeInTheDocument();
});

test('avisa quando o sistema mudou ou foi excluído', async () => {
  let atual = avaliacao({ proximo: proximo('DC5') }, { ativoAlterado: true });
  simularApi({ ...perfil('ANALISTA'), [`GET ${A}`]: () => json(atual) });
  abrir(`/avaliacoes/${ID}`);
  expect(await screen.findByText(/mudaram desde o início/)).toBeInTheDocument();
  atual = avaliacao(
    { proximo: proximo('DC5') },
    { editavel: false, sistema: { ...resumo.sistema, excluido: true } },
  );
  abrir(`/avaliacoes/${ID}`);
  expect(await screen.findByText(/não pode mais ser alterado nem concluído/)).toBeInTheDocument();
});

test('lista filtra por situação e trata vazio e avaliação inexistente', async () => {
  simularApi({
    ...perfil('ADMINISTRADOR'),
    'GET /api/avaliacoes?page=0&size=20': () => pagina(resumo),
    'GET /api/avaliacoes?situacao=REVISADA&page=0&size=20': () => pagina(),
    [`GET ${A}`]: () => problema(404, 'NAO_ENCONTRADO'),
  });
  const router = abrir('/avaliacoes');
  expect(await screen.findByRole('row', { name: /Folha/ })).toHaveTextContent(
    /FolhaEm rascunhoWER-2025-v1Pessoa Exemplo/,
  );
  await userEvent.selectOptions(screen.getByLabelText('Situação'), 'Revisada');
  await userEvent.click(screen.getByRole('button', { name: 'Filtrar' }));
  expect(await screen.findByText('Nenhuma avaliação encontrada')).toBeInTheDocument();
  await router.navigate(`/avaliacoes/${ID}`);
  expect(await screen.findByText('Avaliação não encontrada')).toBeInTheDocument();
});

test('RF06: inicia a avaliação pela página do sistema, com a versão escolhida', async () => {
  const sistema = {
    id: SISTEMA,
    nome: 'Folha',
    ambiente: 'PRODUCAO',
    criticidade: 'ALTA',
    situacao: 'SEM_AVALIACAO',
    descricao: 'D',
    arquitetura: null,
    criadoEm: INSTANTE,
    atualizadoEm: INSTANTE,
    versao: 0,
  };
  const S = `/api/sistemas/${SISTEMA}`;
  const modelo = (id: string, identificador: string) => ({
    id,
    identificador,
    global: false,
    status: 'PUBLICADO',
    publicadoEm: INSTANTE,
  });
  const chamadas = simularApi({
    ...perfil('ANALISTA'),
    [`GET ${S}`]: () => json(sistema),
    [`GET ${S}/tecnologias?page=0&size=20`]: () => pagina(),
    [`GET ${S}/dependencias?sentido=SAIDA&page=0&size=20`]: () => pagina(),
    [`GET ${S}/dependencias?sentido=ENTRADA&page=0&size=20`]: () => pagina(),
    [`GET ${S}/avaliacoes?page=0&size=20`]: () => pagina(),
    'GET /api/modelos?status=PUBLICADO&page=0&size=100': () =>
      pagina(modelo(WER, 'WER-2025-v1'), modelo(ID, 'v-2')),
    [`POST ${S}/avaliacoes`]: () => json(avaliacao({ proximo: proximo('DC5') }), 201),
    [`GET ${A}`]: () => json(avaliacao({ proximo: proximo('DC5') })),
  });
  const router = abrir(`/sistemas/${SISTEMA}`);
  expect(await screen.findByText('Este sistema ainda não foi avaliado.')).toBeInTheDocument();
  await userEvent.click(screen.getByRole('button', { name: 'Nova avaliação' }));
  const dialogo = screen.getByRole('dialog', { name: 'Avaliar Folha' });
  await userEvent.click(await within(dialogo).findByRole('button', { name: 'Iniciar avaliação' }));
  expect(within(dialogo).getByText('Escolha a versão do modelo.')).toBeInTheDocument();
  await userEvent.selectOptions(within(dialogo).getByLabelText('Versão do modelo'), 'WER-2025-v1');
  await userEvent.click(within(dialogo).getByRole('button', { name: 'Iniciar avaliação' }));
  expect(await screen.findByRole('group', { name: 'Pergunta DC5?' })).toBeInTheDocument();
  expect(router.state.location.pathname).toBe(`/avaliacoes/${ID}`);
  expect(chamadas.find((c) => c.rota === `POST ${S}/avaliacoes`)?.corpo).toEqual({ modeloId: WER });
});
