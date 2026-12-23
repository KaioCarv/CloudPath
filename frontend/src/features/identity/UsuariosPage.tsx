import { Link, useSearchParams } from 'react-router';
import { estiloBotao } from '../../components/ui/Button';
import { DataTable, Pagination, type Coluna } from '../../components/ui/DataTable';
import { EmptyState, ErrorState } from '../../components/ui/Estados';
import { PageHeader } from '../../components/ui/PageHeader';
import { Skeleton } from '../../components/ui/Skeleton';
import { useUsuarios, type Usuario } from './api';
import { ListaPerfis, SituacaoUsuario } from './DadosPessoa';

const COLUNAS: Coluna<Usuario>[] = [
  {
    titulo: 'Nome',
    celula: (u) => (
      <>
        <Link to={`/usuarios/${u.id}`} className="text-primaria-forte font-medium underline">
          {u.nome}
        </Link>
        <span className="text-texto-secundario text-pequeno block break-all">{u.email}</span>
      </>
    ),
  },
  { titulo: 'Perfis', celula: (u) => <ListaPerfis perfis={u.perfis} /> },
  { titulo: 'Situação', celula: (u) => <SituacaoUsuario usuario={u} /> },
];

/** Na URL a página começa em um; valor inválido volta à primeira. */
function lerPagina(valor: string | null) {
  const numero = Number(valor);
  return Number.isInteger(numero) && numero >= 1 && numero <= 100_000 ? numero - 1 : 0;
}

export function UsuariosPage() {
  const [parametros, definirParametros] = useSearchParams();
  const pagina = lerPagina(parametros.get('pagina'));
  const consulta = useUsuarios(pagina);

  return (
    <>
      <PageHeader
        titulo="Usuários"
        descricao="Pessoas com acesso à sua organização."
        acoes={
          <Link to="/usuarios/novo" className={estiloBotao('primario')}>
            Novo usuário
          </Link>
        }
      />
      {consulta.isPending && <Skeleton linhas={5} rotulo="Carregando usuários" />}
      {consulta.isError && (
        <ErrorState
          titulo="Não foi possível carregar os usuários"
          erro={consulta.error}
          aoTentarNovamente={() => void consulta.refetch()}
        />
      )}
      {consulta.isSuccess && (
        <>
          {consulta.data.itens.length === 0 ? (
            <EmptyState titulo="Nenhum usuário nesta página">
              <Link to="/usuarios" className="text-primaria-forte underline">
                Voltar à primeira página
              </Link>
            </EmptyState>
          ) : (
            <DataTable
              legenda="Usuários da organização"
              colunas={COLUNAS}
              itens={consulta.data.itens}
              chave={(u) => u.id}
            />
          )}
          {consulta.data.itens.length > 0 && (
            <Pagination
              pagina={consulta.data.pagina}
              totalPaginas={consulta.data.totalPaginas}
              totalItens={consulta.data.totalItens}
              aoMudar={(p) => definirParametros(p === 0 ? {} : { pagina: String(p + 1) })}
            />
          )}
        </>
      )}
    </>
  );
}
