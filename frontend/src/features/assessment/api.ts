import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { z } from 'zod';
import { requisitar } from '../../lib/api';
import { esquemaPagina } from '../../lib/paginacao';
import {
  esquemaAmbiente,
  esquemaCriticidade,
  esquemaSituacao,
  type Situacao,
} from '../inventory/api';

const esquemaStatus = z.enum(['RASCUNHO', 'CONCLUIDA']);
export type StatusAvaliacao = z.infer<typeof esquemaStatus>;

const esquemaValor = z.enum(['SIM', 'NAO', 'DESCONHECIDO']);
export type Valor = z.infer<typeof esquemaValor>;

const esquemaRestricao = z.enum(['SIM', 'NAO', 'NAO_VERIFICADA']);
export type Restricao = z.infer<typeof esquemaRestricao>;

const esquemaIdentificacao = z.object({
  id: z.uuid(),
  sistema: z.object({ id: z.uuid(), nome: z.string(), excluido: z.boolean() }),
  modelo: z.object({ id: z.uuid(), identificador: z.string() }),
  autor: z.object({ id: z.uuid(), nome: z.string() }),
  status: esquemaStatus,
  criadaEm: z.iso.datetime(),
  atualizadaEm: z.iso.datetime(),
  concluidaEm: z.iso.datetime().nullable(),
});
const esquemaResumo = esquemaIdentificacao.extend({ situacao: esquemaSituacao });
export type AvaliacaoResumo = z.infer<typeof esquemaResumo>;

const esquemaCriterio = z.object({
  criterio: z.string(),
  dimensao: z.string(),
  pergunta: z.string(),
});

const esquemaRespondido = esquemaCriterio.extend({
  resposta: esquemaValor,
  justificativa: z.string().nullable(),
  evidencia: z.string().nullable(),
  respondidaEm: z.iso.datetime(),
});
export type CriterioRespondido = z.infer<typeof esquemaRespondido>;

/** `registro`: resposta DESCONHECIDO vigente ou resposta que deixou de valer. */
const esquemaProximo = esquemaCriterio.extend({
  registro: z
    .object({
      valor: esquemaValor,
      justificativa: z.string().nullable(),
      evidencia: z.string().nullable(),
      respondidaEm: z.iso.datetime(),
      invalidada: z.boolean(),
    })
    .nullable(),
});
export type ProximoCriterio = z.infer<typeof esquemaProximo>;

const esquemaVinculo = z.object({
  sistemaId: z.uuid().nullable(),
  nome: z.string(),
  tipo: z.string(),
  criticidade: esquemaCriticidade,
  descricao: z.string(),
});

/** Cópia dos dados do sistema guardada pela avaliação. */
const esquemaAtivo = z.object({
  nome: z.string(),
  descricao: z.string(),
  arquitetura: z.string().nullable(),
  ambiente: esquemaAmbiente,
  criticidade: esquemaCriticidade,
  tecnologias: z.array(
    z.object({
      tipo: z.string(),
      nome: z.string(),
      versaoTecnologia: z.string().nullable(),
      evidencia: z.string().nullable(),
    }),
  ),
  dependencias: z.array(esquemaVinculo),
  dependentes: z.array(esquemaVinculo),
});
export type Ativo = z.infer<typeof esquemaAtivo>;

export const esquemaAvaliacao = esquemaIdentificacao.extend({
  versao: z.number(),
  editavel: z.boolean(),
  ativo: esquemaAtivo,
  ativoAlterado: z.boolean(),
  resultado: z.object({
    estrategia: z.string().nullable(),
    caminho: z.array(esquemaRespondido),
    proximo: esquemaProximo.nullable(),
  }),
  /** Nula em rascunho e no que foi concluído antes de a declaração existir. */
  restricao: z.object({ conhecida: esquemaRestricao, descricao: z.string().nullable() }).nullable(),
  recomendacao: z
    .object({ estrategia: z.string(), justificativa: z.string(), criadaEm: z.iso.datetime() })
    .nullable(),
});
export type Avaliacao = z.infer<typeof esquemaAvaliacao>;

export type DadosConclusao = { restricaoConhecida: Restricao; restricaoDescricao: string };
export type DadosResposta = { valor: Valor; justificativa: string; evidencia: string };

const rota = (id: string, ...partes: string[]) =>
  ['/api/avaliacoes', ...[id, ...partes].map(encodeURIComponent)].join('/');

type Filtro = { situacao?: Situacao; status?: StatusAvaliacao; sistemaId?: string };

export function useAvaliacoes(filtro: Filtro, pagina: number, tamanho = 20) {
  const parametros = new URLSearchParams({
    ...filtro,
    page: String(pagina),
    size: String(tamanho),
  });
  return useQuery({
    queryKey: ['avaliacoes', 'lista', parametros.toString()],
    queryFn: () =>
      requisitar('GET', `/api/avaliacoes?${parametros}`, { esquema: esquemaPagina(esquemaResumo) }),
    placeholderData: keepPreviousData,
  });
}

export const useAvaliacoesDoSistema = (sistemaId: string, pagina: number) =>
  useQuery({
    queryKey: ['avaliacoes', 'sistema', sistemaId, pagina],
    queryFn: () =>
      requisitar(
        'GET',
        `/api/sistemas/${encodeURIComponent(sistemaId)}/avaliacoes?page=${pagina}&size=20`,
        { esquema: esquemaPagina(esquemaResumo) },
      ),
    placeholderData: keepPreviousData,
  });

export const useAvaliacao = (id: string) =>
  useQuery({
    queryKey: ['avaliacoes', id],
    queryFn: () => requisitar('GET', rota(id), { esquema: esquemaAvaliacao }),
  });

/**
 * Guarda a resposta e atualiza as consultas também após recusa, que indica dados desatualizados. A situação
 * exibida no inventário depende das avaliações.
 */
function useAtualizarAvaliacoes() {
  const cliente = useQueryClient();
  return {
    onSuccess: (a: Avaliacao) => cliente.setQueryData(['avaliacoes', a.id], a),
    onSettled: () => {
      void cliente.invalidateQueries({ queryKey: ['sistemas'] });
      return cliente.invalidateQueries({ queryKey: ['avaliacoes'] });
    },
  };
}

export const useCriarAvaliacao = (sistemaId: string) =>
  useMutation({
    mutationFn: (modeloId: string) =>
      requisitar('POST', `/api/sistemas/${encodeURIComponent(sistemaId)}/avaliacoes`, {
        corpo: { modeloId },
        esquema: esquemaAvaliacao,
      }),
    ...useAtualizarAvaliacoes(),
  });

export const useResponder = (id: string) =>
  useMutation({
    mutationFn: ({ criterio, ...corpo }: DadosResposta & { criterio: string; versao: number }) =>
      requisitar('PUT', rota(id, 'respostas', criterio), { corpo, esquema: esquemaAvaliacao }),
    ...useAtualizarAvaliacoes(),
  });

export const useConcluir = (id: string) =>
  useMutation({
    mutationFn: (corpo: DadosConclusao & { versao: number }) =>
      requisitar('POST', rota(id, 'concluir'), { corpo, esquema: esquemaAvaliacao }),
    ...useAtualizarAvaliacoes(),
  });
