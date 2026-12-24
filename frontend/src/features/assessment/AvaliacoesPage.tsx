import { useState } from 'react';
import { Link, useSearchParams } from 'react-router';
import { DataTable, Pagination, type Coluna } from '../../components/ui/DataTable';
import { EmptyState, ErrorState } from '../../components/ui/Estados';
import { FilterBar } from '../../components/ui/FilterBar';
import { PageHeader } from '../../components/ui/PageHeader';
import { Select } from '../../components/ui/Select';
import { Skeleton } from '../../components/ui/Skeleton';
import { formatarDataHora } from '../../lib/formato';
import { lerPagina } from '../../lib/paginacao';
import { useAvaliacoes, type AvaliacaoResumo, type StatusAvaliacao } from './api';
import { LinkAvaliacao, Status } from './Elementos';
import { NOME_STATUS } from './rotulos';

const COLUNAS: Coluna<AvaliacaoResumo>[] = [
  {
    titulo: 'Sistema',
    celula: (a) => (
      <>
        <LinkAvaliacao id={a.id}>{a.sistema.nome}</LinkAvaliacao>
        {a.sistema.excluido && (
          <div className="text-texto-secundario text-pequeno">Excluído do inventário</div>
        )}
      </>
    ),
  },
  { titulo: 'Situação', celula: (a) => <Status status={a.status} /> },
  { titulo: 'Modelo', celula: (a) => a.modelo.identificador },
  { titulo: 'Autor', celula: (a) => a.autor.nome },
  { titulo: 'Última alteração', celula: (a) => formatarDataHora(a.atualizadaEm) },
];

const lerStatus = (valor: string | null): StatusAvaliacao | undefined =>
  valor === 'RASCUNHO' || valor === 'CONCLUIDA' ? valor : undefined;

export function AvaliacoesPage() {
  const [parametros, definirParametros] = useSearchParams();
  const status = lerStatus(parametros.get('status'));
  const pagina = lerPagina(parametros.get('pagina'));
  const [escolhido, definirEscolhido] = useState<string>(status ?? '');
  const consulta = useAvaliacoes(status ? { status } : {}, pagina);

  const ir = (novoStatus: string, novaPagina = 0) =>
    definirParametros({
      ...(novoStatus && { status: novoStatus }),
      ...(novaPagina > 0 && { pagina: String(novaPagina + 1) }),
    });

  return (
    <>
      <PageHeader
        titulo="Avaliações"
        descricao="Diagnósticos de migração da organização. Para iniciar um, abra o sistema no inventário."
      />
      <FilterBar
        rotulo="Filtrar avaliações"
        filtrado={status !== undefined}
        aoFiltrar={() => ir(escolhido)}
        aoLimpar={() => {
          definirEscolhido('');
          ir('');
        }}
      >
        <Select
          rotulo="Situação"
          vazio="Todas"
          opcoes={Object.entries(NOME_STATUS).map(([valor, rotulo]) => ({ valor, rotulo }))}
          value={escolhido}
          onChange={(e) => definirEscolhido(e.target.value)}
        />
      </FilterBar>
      {consulta.isPending && <Skeleton rotulo="Carregando avaliações" />}
      {consulta.isError && (
        <ErrorState
          titulo="Não foi possível carregar as avaliações"
          erro={consulta.error}
          aoTentarNovamente={() => void consulta.refetch()}
        />
      )}
      {consulta.isSuccess && consulta.data.itens.length === 0 && (
        <EmptyState titulo="Nenhuma avaliação encontrada">
          {status || pagina > 0 ? (
            'Mude o filtro ou volte à primeira página.'
          ) : (
            <Link to="/sistemas" className="text-primaria-forte underline">
              Escolher um sistema no inventário
            </Link>
          )}
        </EmptyState>
      )}
      {consulta.isSuccess && consulta.data.itens.length > 0 && (
        <DataTable
          legenda="Lista de avaliações"
          colunas={COLUNAS}
          itens={consulta.data.itens}
          chave={(a) => a.id}
        />
      )}
      {consulta.isSuccess && (consulta.data.itens.length > 0 || pagina > 0) && (
        <Pagination
          pagina={consulta.data.pagina}
          totalPaginas={consulta.data.totalPaginas}
          totalItens={consulta.data.totalItens}
          aoMudar={(p) => ir(status ?? '', p)}
        />
      )}
    </>
  );
}
