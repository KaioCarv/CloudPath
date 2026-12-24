import type { ReactNode } from 'react';
import { EmptyState, ErrorState } from '../../components/ui/Estados';
import { PageHeader } from '../../components/ui/PageHeader';
import { Skeleton } from '../../components/ui/Skeleton';
import { ApiError } from '../../lib/api';
import { useModelo, type Modelo } from './api';
import { VoltarAosModelos } from './Elementos';

type Props = {
  id: string;
  children: (modelo: Modelo, recarregar: () => Promise<Modelo | undefined>) => ReactNode;
};

/** Carrega um modelo e trata os estados comuns às telas de detalhe e edição. */
export function ConsultaModelo({ id, children }: Props) {
  const consulta = useModelo(id);
  const inexistente =
    consulta.error instanceof ApiError && [400, 404].includes(consulta.error.status);
  if (consulta.data && !inexistente) {
    return children(consulta.data, async () => (await consulta.refetch()).data);
  }
  return (
    <>
      <PageHeader titulo="Modelo de decisão" acima={<VoltarAosModelos />} />
      {consulta.isPending && <Skeleton linhas={5} rotulo="Carregando modelo" />}
      {inexistente && (
        <EmptyState titulo="Modelo não encontrado">
          Verifique o endereço ou volte à lista de modelos.
        </EmptyState>
      )}
      {consulta.isError && !inexistente && (
        <ErrorState
          titulo="Não foi possível carregar o modelo"
          erro={consulta.error}
          aoTentarNovamente={() => void consulta.refetch()}
        />
      )}
    </>
  );
}
