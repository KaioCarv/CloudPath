import type { ReactNode } from 'react';
import { Link } from 'react-router';
import { EmptyState, ErrorState } from '../../components/ui/Estados';
import { PageHeader } from '../../components/ui/PageHeader';
import { Skeleton } from '../../components/ui/Skeleton';
import { ApiError } from '../../lib/api';
import { useUsuario, type Usuario } from './api';

type Props = {
  id: string;
  children: (usuario: Usuario, recarregar: () => Promise<Usuario | undefined>) => ReactNode;
};

/** Carrega um usuário e trata os estados comuns às telas de detalhe e edição. */
export function ConsultaUsuario({ id, children }: Props) {
  const consulta = useUsuario(id);
  if (consulta.data) {
    return children(consulta.data, async () => (await consulta.refetch()).data);
  }
  const inexistente =
    consulta.error instanceof ApiError && [400, 404].includes(consulta.error.status);
  return (
    <>
      <PageHeader
        titulo="Usuário"
        acima={
          <Link to="/usuarios" className="text-primaria-forte underline">
            Usuários
          </Link>
        }
      />
      {consulta.isPending && <Skeleton linhas={5} rotulo="Carregando usuário" />}
      {inexistente && (
        <EmptyState titulo="Usuário não encontrado">
          Verifique o endereço ou volte à lista de usuários.
        </EmptyState>
      )}
      {consulta.isError && !inexistente && (
        <ErrorState
          titulo="Não foi possível carregar o usuário"
          erro={consulta.error}
          aoTentarNovamente={() => void consulta.refetch()}
        />
      )}
    </>
  );
}
