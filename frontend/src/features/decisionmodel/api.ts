import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { z } from 'zod';
import { ApiError, requisitar } from '../../lib/api';
import { esquemaPagina } from '../../lib/paginacao';

const esquemaStatus = z.enum(['RASCUNHO', 'PUBLICADO']);
export type StatusModelo = z.infer<typeof esquemaStatus>;

const esquemaResumo = z.object({
  id: z.uuid(),
  identificador: z.string(),
  global: z.boolean(),
  status: esquemaStatus,
  publicadoEm: z.iso.datetime().nullable(),
});
export type ModeloResumo = z.infer<typeof esquemaResumo>;

/** O destino é o código de outro critério ou uma estratégia; nulo enquanto não definido. */
const esquemaCriterio = z.object({
  codigo: z.string(),
  dimensao: z.string(),
  pergunta: z.string(),
  sim: z.string().nullable(),
  nao: z.string().nullable(),
});
export type Criterio = z.infer<typeof esquemaCriterio>;

const esquemaArvore = z.object({
  inicial: z.string().nullable(),
  criterios: z.array(esquemaCriterio),
});
export type Arvore = z.infer<typeof esquemaArvore>;

const esquemaModelo = esquemaResumo.extend({
  descricao: z.string(),
  base: z.object({ id: z.uuid(), identificador: z.string() }).nullable(),
  criadoEm: z.iso.datetime(),
  atualizadoEm: z.iso.datetime(),
  versao: z.number(),
  arvore: esquemaArvore,
});
export type Modelo = z.infer<typeof esquemaModelo>;

const esquemaProblemas = z.object({ problemas: z.array(z.object({ mensagem: z.string() })) });
const esquemaValidacao = esquemaProblemas.extend({ valido: z.boolean() });

/** O que impediu a publicação, segundo a recusa do servidor. */
export const problemasDoErro = (erro: unknown): string[] =>
  erro instanceof ApiError
    ? (esquemaProblemas.safeParse(erro.corpo).data?.problemas.map((p) => p.mensagem) ?? [])
    : [];

export type DadosNovoModelo = { identificador: string; descricao: string; modeloBaseId: string };
export type AlteracaoModelo = {
  versao: number;
  identificador: string;
  descricao: string;
  arvore: Arvore;
};

const rota = (id: string, acao = '') => `/api/modelos/${encodeURIComponent(id)}${acao}`;

export function useModelos(filtro: { status?: StatusModelo }, pagina = 0, tamanho = 20) {
  const parametros = new URLSearchParams({
    ...filtro,
    page: String(pagina),
    size: String(tamanho),
  });
  return useQuery({
    queryKey: ['modelos', 'lista', parametros.toString()],
    queryFn: () =>
      requisitar('GET', `/api/modelos?${parametros}`, { esquema: esquemaPagina(esquemaResumo) }),
    placeholderData: keepPreviousData,
  });
}

export const useModelo = (id: string) =>
  useQuery({
    queryKey: ['modelos', id],
    queryFn: () => requisitar('GET', rota(id), { esquema: esquemaModelo }),
  });

/** Guarda a resposta e atualiza as consultas também após recusa, que indica dados desatualizados. */
function useAtualizarModelos() {
  const cliente = useQueryClient();
  return {
    onSuccess: (modelo: Modelo) => cliente.setQueryData(['modelos', modelo.id], modelo),
    onSettled: () => cliente.invalidateQueries({ queryKey: ['modelos'] }),
  };
}

export const useCriarModelo = () =>
  useMutation({
    mutationFn: (dados: DadosNovoModelo) =>
      requisitar('POST', '/api/modelos', { corpo: dados, esquema: esquemaModelo }),
    ...useAtualizarModelos(),
  });

export const useAlterarModelo = (id: string) =>
  useMutation({
    mutationFn: (dados: AlteracaoModelo) =>
      requisitar('PATCH', rota(id), { corpo: dados, esquema: esquemaModelo }),
    ...useAtualizarModelos(),
  });

/** A versão não vai ao servidor: identifica a que conteúdo o resultado se refere. */
export const useValidarModelo = (id: string) =>
  useMutation({
    mutationFn: async (versao: number) => ({
      versao,
      ...(await requisitar('POST', rota(id, '/validar'), { esquema: esquemaValidacao })),
    }),
  });

export const usePublicarModelo = (id: string) =>
  useMutation({
    mutationFn: (versao: number) =>
      requisitar('POST', rota(id, '/publicar'), { corpo: { versao }, esquema: esquemaModelo }),
    ...useAtualizarModelos(),
  });
