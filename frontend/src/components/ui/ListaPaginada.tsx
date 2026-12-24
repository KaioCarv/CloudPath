import type { UseQueryResult } from '@tanstack/react-query';
import type { Pagina } from '../../lib/paginacao';
import { Button } from './Button';
import { DataTable, Pagination, type Coluna } from './DataTable';
import { ErrorState } from './Estados';
import { Skeleton } from './Skeleton';

type Props<T> = {
  /** Nome da lista no plural, usado nos rótulos. */
  nome: string;
  vazio: string;
  consulta: UseQueryResult<Pagina<T>>;
  colunas: Coluna<T>[];
  aoMudarPagina: (pagina: number) => void;
};

/** Lista de uma seção de página, com os estados da consulta e a paginação, exibida só se necessária. */
export function ListaPaginada<T extends { id: string }>(p: Props<T>) {
  const { consulta } = p;
  const nome = p.nome.toLowerCase();
  return (
    <>
      {consulta.isPending && <Skeleton rotulo={`Carregando ${nome}`} />}
      {consulta.isError && (
        <ErrorState
          titulo="Não foi possível carregar esta lista"
          erro={consulta.error}
          aoTentarNovamente={() => void consulta.refetch()}
        />
      )}
      {consulta.isSuccess && consulta.data.itens.length === 0 && (
        <div className="border-divisoria rounded-painel bg-superficie text-texto-secundario border p-4">
          {consulta.data.pagina === 0 ? (
            p.vazio
          ) : (
            <Button onClick={() => p.aoMudarPagina(0)}>Voltar à primeira página</Button>
          )}
        </div>
      )}
      {consulta.isSuccess && consulta.data.itens.length > 0 && (
        <DataTable
          legenda={`Lista de ${nome}`}
          colunas={p.colunas}
          itens={consulta.data.itens}
          chave={(i) => i.id}
        />
      )}
      {consulta.isSuccess && consulta.data.totalPaginas > 1 && (
        <Pagination
          rotulo={`Paginação de ${nome}`}
          pagina={consulta.data.pagina}
          totalPaginas={consulta.data.totalPaginas}
          totalItens={consulta.data.totalItens}
          aoMudar={p.aoMudarPagina}
        />
      )}
    </>
  );
}
