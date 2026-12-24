import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { z } from 'zod';
import { ApiError, requisitar } from '../../lib/api';
import { esquemaAvaliacao } from '../assessment/api';

const esquemaTipo = z.enum(['ANALISE_RESTRICAO', 'PLANO_DESATIVACAO', 'VERIFICACAO_DEPENDENCIAS']);
export type TipoPreRequisito = z.infer<typeof esquemaTipo>;

const esquemaDecisao = z.enum(['CONFIRMA', 'DIVERGE']);
export type Decisao = z.infer<typeof esquemaDecisao>;

const esquemaPessoa = z.object({ id: z.uuid(), nome: z.string() });

const esquemaRegistro = z.object({
  descricao: z.string(),
  evidencia: z.string().nullable(),
  responsavel: esquemaPessoa,
  registradoEm: z.iso.datetime(),
});
export type RegistroPreRequisito = z.infer<typeof esquemaRegistro>;

/** `exigido` para a estratégia aprovada ou, antes da revisão, para a recomendada. O primeiro registro vale. */
const esquemaPreRequisito = z.object({
  tipo: esquemaTipo,
  exigido: z.boolean(),
  registros: z.array(esquemaRegistro),
});
export type PreRequisito = z.infer<typeof esquemaPreRequisito>;

const esquemaRevisao = z.object({
  numero: z.number(),
  decisao: esquemaDecisao,
  estrategiaAlternativa: z.string().nullable(),
  motivo: z.string().nullable(),
  gestor: esquemaPessoa,
  revisadaEm: z.iso.datetime(),
});
export type Revisao = z.infer<typeof esquemaRevisao>;

/** A primeira revisão da lista é a que vale. */
const esquemaAprovacao = z.object({
  situacao: z.enum(['AGUARDANDO_REVISAO', 'BLOQUEADA', 'CONFIRMADA', 'DIVERGENTE']),
  versao: z.number(),
  podeRevisar: z.boolean(),
  preRequisitos: z.array(esquemaPreRequisito),
  revisoes: z.array(esquemaRevisao),
});
export type Aprovacao = z.infer<typeof esquemaAprovacao>;

const esquemaRelatorio = z.object({
  emitidoEm: z.iso.datetime(),
  avaliacao: esquemaAvaliacao,
  aprovacao: esquemaAprovacao,
});
export type Relatorio = z.infer<typeof esquemaRelatorio>;

export type DadosRevisao = {
  decisao: Decisao;
  estrategiaAlternativa: string | null;
  motivo: string;
};
export type DadosPreRequisito = { descricao: string; evidencia: string };

const ROTA_DO_TIPO: Record<TipoPreRequisito, string> = {
  ANALISE_RESTRICAO: 'analise-restricao',
  PLANO_DESATIVACAO: 'plano-desativacao',
  VERIFICACAO_DEPENDENCIAS: 'verificacao-dependencias',
};

const rota = (id: string, recurso: string) =>
  `/api/avaliacoes/${encodeURIComponent(id)}/${recurso}`;

export const useAprovacao = (id: string) =>
  useQuery({
    queryKey: ['avaliacoes', id, 'revisoes'],
    queryFn: () => requisitar('GET', rota(id, 'revisoes'), { esquema: esquemaAprovacao }),
  });

export const useRelatorio = (id: string | undefined) =>
  useQuery({
    queryKey: ['avaliacoes', id, 'relatorio'],
    queryFn: () => requisitar('GET', rota(id ?? '', 'relatorio'), { esquema: esquemaRelatorio }),
    enabled: id !== undefined,
  });

/** O JSON é entregue como veio da API, sem passar pelo esquema da interface. */
export const useBaixarRelatorio = (id: string) =>
  useMutation({
    mutationFn: () => requisitar('GET', rota(id, 'relatorio'), { esquema: z.unknown() }),
    onSuccess: (dados) => {
      const url = URL.createObjectURL(
        new Blob([JSON.stringify(dados, null, 2)], { type: 'application/json' }),
      );
      const link = document.createElement('a');
      link.href = url;
      link.download = `relatorio-${id}.json`;
      link.click();
      URL.revokeObjectURL(url);
    },
  });

/** Atualiza também após recusa, que indica dados desatualizados. A situação aparece no inventário. */
function useAtualizarAprovacao(id: string) {
  const cliente = useQueryClient();
  return {
    onSuccess: (a: Aprovacao) => cliente.setQueryData(['avaliacoes', id, 'revisoes'], a),
    onSettled: () => {
      void cliente.invalidateQueries({ queryKey: ['sistemas'] });
      return cliente.invalidateQueries({ queryKey: ['avaliacoes'] });
    },
  };
}

export const useRevisar = (id: string) =>
  useMutation({
    mutationFn: (corpo: DadosRevisao & { versao: number }) =>
      requisitar('POST', rota(id, 'revisoes'), { corpo, esquema: esquemaAprovacao }),
    ...useAtualizarAprovacao(id),
  });

export const useRegistrarPreRequisito = (id: string, tipo: TipoPreRequisito) =>
  useMutation({
    mutationFn: (corpo: DadosPreRequisito) =>
      requisitar('POST', rota(id, `pre-requisitos/${ROTA_DO_TIPO[tipo]}`), {
        corpo,
        esquema: esquemaAprovacao,
      }),
    ...useAtualizarAprovacao(id),
  });

const esquemaPendencias = z.object({ pendencias: z.array(esquemaTipo) });

/** O que falta registrar para a estratégia escolhida, quando for esse o motivo da recusa. */
export function pendenciasDoErro(erro: unknown): TipoPreRequisito[] {
  if (!(erro instanceof ApiError) || erro.codigo !== 'PRE_REQUISITO_PENDENTE') return [];
  return esquemaPendencias.safeParse(erro.corpo).data?.pendencias ?? [];
}
