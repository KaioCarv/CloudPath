import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { z } from 'zod';
import { ApiError, requisitar } from '../../lib/api';
import { esquemaPagina } from '../../lib/paginacao';

export const esquemaAmbiente = z.enum(['DESENVOLVIMENTO', 'HOMOLOGACAO', 'PRODUCAO']);
export const esquemaCriticidade = z.enum(['BAIXA', 'MEDIA', 'ALTA', 'CRITICA']);
export const esquemaSituacao = z.enum([
  'SEM_AVALIACAO',
  'EM_RASCUNHO',
  'AGUARDANDO_REVISAO',
  'REVISADA',
]);
export type Ambiente = z.infer<typeof esquemaAmbiente>;
export type Criticidade = z.infer<typeof esquemaCriticidade>;
export type Situacao = z.infer<typeof esquemaSituacao>;

const esquemaResumo = z.object({
  id: z.uuid(),
  nome: z.string(),
  ambiente: esquemaAmbiente,
  criticidade: esquemaCriticidade,
  situacao: esquemaSituacao,
});
export type SistemaResumo = z.infer<typeof esquemaResumo>;

const esquemaSistema = esquemaResumo.extend({
  descricao: z.string(),
  arquitetura: z.string().nullable(),
  criadoEm: z.iso.datetime(),
  atualizadoEm: z.iso.datetime(),
  versao: z.number(),
});
export type Sistema = z.infer<typeof esquemaSistema>;

const esquemaTecnologia = z.object({
  id: z.uuid(),
  tipo: z.string(),
  nome: z.string(),
  versaoTecnologia: z.string().nullable(),
  evidencia: z.string().nullable(),
  versao: z.number(),
});
export type Tecnologia = z.infer<typeof esquemaTecnologia>;

const esquemaReferencia = z.object({ id: z.uuid(), nome: z.string() });
export type Referencia = z.infer<typeof esquemaReferencia>;

const esquemaDependencia = z.object({
  id: z.uuid(),
  origem: esquemaReferencia,
  destino: esquemaReferencia.nullable(),
  nomeExterno: z.string().nullable(),
  tipo: z.string(),
  criticidade: esquemaCriticidade,
  descricao: z.string(),
  versao: z.number(),
});
export type Dependencia = z.infer<typeof esquemaDependencia>;

/** Texto vazio nos campos opcionais significa "não informado". */
export type DadosSistema = {
  nome: string;
  descricao: string;
  arquitetura: string;
  ambiente: Ambiente;
  criticidade: Criticidade;
};
export type DadosTecnologia = {
  tipo: string;
  nome: string;
  versaoTecnologia: string;
  evidencia: string;
};
export type DadosDependencia = {
  tipo: string;
  criticidade: Criticidade;
  descricao: string;
} & ({ destinoId: string } | { nomeExterno: string });

export type Filtros = {
  nome: string;
  ambiente: Ambiente | '';
  criticidade: Criticidade | '';
  situacao: Situacao | '';
};

export type Sentido = 'SAIDA' | 'ENTRADA';

const esquemaEmUso = z.object({ dependentes: z.array(esquemaReferencia) });

/** Sistemas que impediram a exclusão, segundo a recusa do servidor. */
export const dependentesDoErro = (erro: unknown): Referencia[] =>
  erro instanceof ApiError ? (esquemaEmUso.safeParse(erro.corpo).data?.dependentes ?? []) : [];

const rota = (id: string, ...partes: string[]) =>
  ['/api/sistemas', ...[id, ...partes].map(encodeURIComponent)].join('/');

export function useSistemas(filtros: Partial<Filtros>, pagina = 0, tamanho = 20) {
  const parametros = new URLSearchParams(
    Object.entries(filtros).filter(([, valor]) => valor !== ''),
  );
  parametros.set('page', String(pagina));
  parametros.set('size', String(tamanho));
  return useQuery({
    queryKey: ['sistemas', 'lista', parametros.toString()],
    queryFn: () =>
      requisitar('GET', `/api/sistemas?${parametros}`, { esquema: esquemaPagina(esquemaResumo) }),
    placeholderData: keepPreviousData,
  });
}

export const useSistema = (id: string) =>
  useQuery({
    queryKey: ['sistemas', id],
    queryFn: () => requisitar('GET', rota(id), { esquema: esquemaSistema }),
  });

export const useTecnologias = (id: string, pagina: number) =>
  useQuery({
    queryKey: ['sistemas', id, 'tecnologias', pagina],
    queryFn: () =>
      requisitar('GET', `${rota(id, 'tecnologias')}?page=${pagina}&size=20`, {
        esquema: esquemaPagina(esquemaTecnologia),
      }),
    placeholderData: keepPreviousData,
  });

export const useDependencias = (id: string, sentido: Sentido, pagina: number) =>
  useQuery({
    queryKey: ['sistemas', id, 'dependencias', sentido, pagina],
    queryFn: () =>
      requisitar('GET', `${rota(id, 'dependencias')}?sentido=${sentido}&page=${pagina}&size=20`, {
        esquema: esquemaPagina(esquemaDependencia),
      }),
    placeholderData: keepPreviousData,
  });

/** Atualiza as consultas também após recusa: um conflito indica que os dados exibidos mudaram. */
function useAtualizarInventario() {
  const cliente = useQueryClient();
  return () => cliente.invalidateQueries({ queryKey: ['sistemas'] });
}

export const useCriarSistema = () =>
  useMutation({
    mutationFn: (dados: DadosSistema) =>
      requisitar('POST', '/api/sistemas', { corpo: dados, esquema: esquemaSistema }),
    onSettled: useAtualizarInventario(),
  });

export const useAlterarSistema = (id: string) =>
  useMutation({
    mutationFn: (dados: DadosSistema & { versao: number }) =>
      requisitar('PATCH', rota(id), { corpo: dados, esquema: esquemaSistema }),
    onSettled: useAtualizarInventario(),
  });

export function useExcluirSistema(id: string) {
  const cliente = useQueryClient();
  return useMutation({
    mutationFn: (versao: number) => requisitar('DELETE', `${rota(id)}?versao=${versao}`),
    // Sem buscar de novo agora: a tela do sistema excluído ainda está aberta e receberia 404.
    onSuccess: () => cliente.invalidateQueries({ queryKey: ['sistemas'], refetchType: 'none' }),
    onError: useAtualizarInventario(),
  });
}

type ItemExistente = { id: string; versao: number };

/** Cria sem `item`; com ele, altera. */
export const useSalvarTecnologia = (sistemaId: string, item?: ItemExistente) =>
  useMutation({
    mutationFn: (dados: DadosTecnologia) =>
      item
        ? requisitar('PATCH', rota(sistemaId, 'tecnologias', item.id), {
            corpo: { ...dados, versao: item.versao },
            esquema: esquemaTecnologia,
          })
        : requisitar('POST', rota(sistemaId, 'tecnologias'), {
            corpo: dados,
            esquema: esquemaTecnologia,
          }),
    onSettled: useAtualizarInventario(),
  });

export const useSalvarDependencia = (sistemaId: string, item?: ItemExistente) =>
  useMutation({
    mutationFn: (dados: DadosDependencia) =>
      item
        ? requisitar('PATCH', rota(sistemaId, 'dependencias', item.id), {
            corpo: { ...dados, versao: item.versao },
            esquema: esquemaDependencia,
          })
        : requisitar('POST', rota(sistemaId, 'dependencias'), {
            corpo: dados,
            esquema: esquemaDependencia,
          }),
    onSettled: useAtualizarInventario(),
  });

export const useRemoverItem = (sistemaId: string, colecao: 'tecnologias' | 'dependencias') =>
  useMutation({
    mutationFn: ({ id, versao }: ItemExistente) =>
      requisitar('DELETE', `${rota(sistemaId, colecao, id)}?versao=${versao}`),
    onSettled: useAtualizarInventario(),
  });
