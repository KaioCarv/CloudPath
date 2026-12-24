import type { ReactNode } from 'react';
import { EmptyState, ErrorState } from '../../components/ui/Estados';
import { PageHeader } from '../../components/ui/PageHeader';
import { Skeleton } from '../../components/ui/Skeleton';
import { ApiError } from '../../lib/api';
import { useSistema, type Sistema } from './api';
import { VoltarAoInventario } from './Elementos';

type Props = {
  id: string;
  children: (sistema: Sistema, recarregar: () => Promise<Sistema | undefined>) => ReactNode;
};

/** Carrega um sistema e trata os estados comuns às telas de detalhe e edição. */
export function ConsultaSistema({ id, children }: Props) {
  const consulta = useSistema(id);
  const inexistente =
    consulta.error instanceof ApiError && [400, 404].includes(consulta.error.status);
  if (consulta.data && !inexistente) {
    return children(consulta.data, async () => (await consulta.refetch()).data);
  }
  return (
    <>
      <PageHeader titulo="Sistema" acima={<VoltarAoInventario />} />
      {consulta.isPending && <Skeleton linhas={5} rotulo="Carregando sistema" />}
      {inexistente && (
        <EmptyState titulo="Sistema não encontrado">
          Ele pode ter sido excluído. Verifique o endereço ou volte ao inventário.
        </EmptyState>
      )}
      {consulta.isError && !inexistente && (
        <ErrorState
          titulo="Não foi possível carregar o sistema"
          erro={consulta.error}
          aoTentarNovamente={() => void consulta.refetch()}
        />
      )}
    </>
  );
}
