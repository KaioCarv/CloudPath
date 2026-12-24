import { Link, useSearchParams } from 'react-router';
import { estiloBotao } from '../../components/ui/Button';
import { DataTable, Pagination, type Coluna } from '../../components/ui/DataTable';
import { EmptyState, ErrorState } from '../../components/ui/Estados';
import { PageHeader } from '../../components/ui/PageHeader';
import { Skeleton } from '../../components/ui/Skeleton';
import { formatarDataHora } from '../../lib/formato';
import { lerPagina } from '../../lib/paginacao';
import { useTemPerfil } from '../identity/api';
import { useModelos, type ModeloResumo } from './api';
import { LinkModelo, Status } from './Elementos';

const COLUNAS: Coluna<ModeloResumo>[] = [
  { titulo: 'Modelo', celula: (m) => <LinkModelo modelo={m} /> },
  { titulo: 'Origem', celula: (m) => (m.global ? 'CloudPath' : 'Organização') },
  { titulo: 'Situação', celula: (m) => <Status status={m.status} /> },
  {
    titulo: 'Publicação',
    celula: (m) =>
      m.publicadoEm ? (
        formatarDataHora(m.publicadoEm)
      ) : (
        <span className="text-texto-secundario">Não publicado</span>
      ),
  },
];

export function ModelosPage() {
  const [parametros, definirParametros] = useSearchParams();
  const administra = useTemPerfil('ADMINISTRADOR');
  const pagina = lerPagina(parametros.get('pagina'));
  const consulta = useModelos({}, pagina);

  return (
    <>
      <PageHeader
        titulo="Modelos de decisão"
        descricao="Versões da árvore de critérios que leva a uma estratégia de migração."
        acoes={
          administra && (
            <Link to="/modelos/novo" className={estiloBotao('primario')}>
              Nova versão
            </Link>
          )
        }
      />
      {consulta.isPending && <Skeleton rotulo="Carregando modelos" />}
      {consulta.isError && (
        <ErrorState
          titulo="Não foi possível carregar os modelos"
          erro={consulta.error}
          aoTentarNovamente={() => void consulta.refetch()}
        />
      )}
      {consulta.isSuccess && consulta.data.itens.length === 0 && (
        <EmptyState titulo="Nenhum modelo nesta página">
          <Link to="/modelos" className="text-primaria-forte underline">
            Voltar à primeira página
          </Link>
        </EmptyState>
      )}
      {consulta.isSuccess && consulta.data.itens.length > 0 && (
        <>
          <DataTable
            legenda="Lista de modelos de decisão"
            colunas={COLUNAS}
            itens={consulta.data.itens}
            chave={(m) => m.id}
          />
          <Pagination
            pagina={consulta.data.pagina}
            totalPaginas={consulta.data.totalPaginas}
            totalItens={consulta.data.totalItens}
            aoMudar={(p) => definirParametros(p > 0 ? { pagina: String(p + 1) } : {})}
          />
        </>
      )}
    </>
  );
}
