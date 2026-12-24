import type { ReactNode } from 'react';
import { BotaoVoltar } from '../../components/ui/BotaoVoltar';
import { EmptyState, ErrorState } from '../../components/ui/Estados';
import { PageHeader } from '../../components/ui/PageHeader';
import { Skeleton } from '../../components/ui/Skeleton';
import { ApiError } from '../../lib/api';
import { temCodigo } from '../../lib/erros';
import { useRelatorio, type Relatorio } from './api';

export const VoltarAAvaliacao = ({ id }: { id: string }) => (
  <BotaoVoltar para={`/avaliacoes/${id}`} destino="a avaliação" />
);

type Props = { id: string; titulo: string; children: (relatorio: Relatorio) => ReactNode };

/** Carrega o relatório e trata espera, falha, avaliação inexistente e rascunho. */
export function ConsultaRelatorio({ id, titulo, children }: Props) {
  const consulta = useRelatorio(id);
  if (consulta.data) return children(consulta.data);
  const { error: erro } = consulta;
  const inexistente = erro instanceof ApiError && [400, 404].includes(erro.status);
  const rascunho = temCodigo(erro, 'AVALIACAO_NAO_CONCLUIDA');
  return (
    <>
      <PageHeader titulo={titulo} acima={<VoltarAAvaliacao id={id} />} />
      {consulta.isPending && <Skeleton linhas={5} rotulo="Carregando relatório" />}
      {inexistente && (
        <EmptyState titulo="Avaliação não encontrada">
          Verifique o endereço ou volte à lista de avaliações.
        </EmptyState>
      )}
      {rascunho && (
        <EmptyState titulo="A avaliação ainda não foi concluída">
          Relatório e comparação ficam disponíveis depois da conclusão.
        </EmptyState>
      )}
      {consulta.isError && !inexistente && !rascunho && (
        <ErrorState
          titulo="Não foi possível carregar o relatório"
          erro={erro}
          aoTentarNovamente={() => void consulta.refetch()}
        />
      )}
    </>
  );
}
