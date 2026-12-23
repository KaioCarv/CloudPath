import { Link, useParams } from 'react-router';
import { EmptyState, ErrorState } from '../../components/ui/Estados';
import { PageHeader } from '../../components/ui/PageHeader';
import { Skeleton } from '../../components/ui/Skeleton';
import { ApiError } from '../../lib/api';
import { formatarDataHora } from '../../lib/formato';
import { useUsuario } from './api';
import { DadosPessoa, ListaPerfis, SituacaoUsuario } from './DadosPessoa';

export function UsuarioPage() {
  const { id = '' } = useParams();
  const consulta = useUsuario(id);
  const inexistente =
    consulta.error instanceof ApiError && [400, 404].includes(consulta.error.status);

  return (
    <>
      <PageHeader
        titulo={consulta.data?.nome ?? 'Usuário'}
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
      {consulta.isSuccess && (
        <DadosPessoa
          dados={[
            ['E-mail', consulta.data.email],
            ['Perfis', <ListaPerfis key="perfis" perfis={consulta.data.perfis} />],
            ['Situação', <SituacaoUsuario key="situacao" ativo={consulta.data.ativo} />],
            ['Cadastro', formatarDataHora(consulta.data.criadoEm)],
          ]}
        />
      )}
    </>
  );
}
