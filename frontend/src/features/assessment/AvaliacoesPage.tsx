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
import { esquemaSituacao, type Situacao } from '../inventory/api';
import { SituacaoAvaliacao } from '../inventory/Elementos';
import { NOME_SITUACAO, opcoes } from '../inventory/rotulos';
import { useAvaliacoes, type AvaliacaoResumo } from './api';
import { LinkAvaliacao } from './Elementos';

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
  { titulo: 'Situação', celula: (a) => <SituacaoAvaliacao situacao={a.situacao} /> },
  { titulo: 'Modelo', celula: (a) => a.modelo.identificador },
  { titulo: 'Autor', celula: (a) => a.autor.nome },
  { titulo: 'Última alteração', celula: (a) => formatarDataHora(a.atualizadaEm) },
];

/** Uma avaliação que existe nunca está "sem avaliação". */
const SITUACOES = opcoes(NOME_SITUACAO).filter((o) => o.valor !== 'SEM_AVALIACAO');

const lerSituacao = (valor: string | null): Situacao | undefined =>
  SITUACOES.some((o) => o.valor === valor) ? esquemaSituacao.parse(valor) : undefined;

export function AvaliacoesPage() {
  const [parametros, definirParametros] = useSearchParams();
  const situacao = lerSituacao(parametros.get('situacao'));
  const pagina = lerPagina(parametros.get('pagina'));
  const [escolhido, definirEscolhido] = useState<string>(situacao ?? '');
  const consulta = useAvaliacoes(situacao ? { situacao } : {}, pagina);

  const ir = (nova: string, novaPagina = 0) =>
    definirParametros({
      ...(nova && { situacao: nova }),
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
        filtrado={situacao !== undefined}
        aoFiltrar={() => ir(escolhido)}
        aoLimpar={() => {
          definirEscolhido('');
          ir('');
        }}
      >
        <Select
          rotulo="Situação"
          vazio="Todas"
          opcoes={SITUACOES}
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
          {situacao || pagina > 0 ? (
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
          aoMudar={(p) => ir(situacao ?? '', p)}
        />
      )}
    </>
  );
}
