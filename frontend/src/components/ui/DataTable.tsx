import type { ReactNode } from 'react';
import { Button } from './Button';

export type Coluna<T> = { titulo: string; celula: (item: T) => ReactNode };

type TabelaProps<T> = {
  legenda: string;
  colunas: Coluna<T>[];
  itens: T[];
  chave: (item: T) => string;
};

export function DataTable<T>({ legenda, colunas, itens, chave }: TabelaProps<T>) {
  return (
    <div
      role="region"
      aria-label={legenda}
      // eslint-disable-next-line jsx-a11y/no-noninteractive-tabindex -- área rolável precisa de foco por teclado
      tabIndex={0}
      className="border-divisoria rounded-painel bg-superficie overflow-x-auto border"
    >
      <table className="w-full text-left">
        <caption className="sr-only">{legenda}</caption>
        <thead className="border-divisoria text-texto-secundario text-pequeno border-b">
          <tr>
            {colunas.map((c) => (
              <th
                key={c.titulo}
                scope="col"
                className="px-3 py-3 font-medium whitespace-nowrap sm:px-4"
              >
                {c.titulo}
              </th>
            ))}
          </tr>
        </thead>
        <tbody className="divide-divisoria divide-y">
          {itens.map((item) => (
            <tr key={chave(item)}>
              {colunas.map((c) => (
                <td key={c.titulo} className="px-3 py-3 align-top sm:px-4">
                  {c.celula(item)}
                </td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

type PaginacaoProps = {
  /** Distingue as paginações quando há mais de uma na página. */
  rotulo?: string;
  pagina: number;
  totalPaginas: number;
  totalItens: number;
  aoMudar: (pagina: number) => void;
};

/** `pagina` começa em zero, como na API; a interface mostra a partir de um. */
export function Pagination({
  rotulo = 'Paginação',
  pagina,
  totalPaginas,
  totalItens,
  aoMudar,
}: PaginacaoProps) {
  return (
    <nav aria-label={rotulo} className="mt-4 flex flex-wrap items-center justify-between gap-3">
      <p className="text-texto-secundario" aria-live="polite">
        {totalItens} {totalItens === 1 ? 'registro' : 'registros'} · Página {pagina + 1} de{' '}
        {Math.max(totalPaginas, 1)}
      </p>
      <div className="flex gap-2">
        <Button disabled={pagina === 0} onClick={() => aoMudar(pagina - 1)}>
          Anterior
        </Button>
        <Button disabled={pagina + 1 >= totalPaginas} onClick={() => aoMudar(pagina + 1)}>
          Próxima
        </Button>
      </div>
    </nav>
  );
}
