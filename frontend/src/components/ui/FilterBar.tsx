import type { ReactNode } from 'react';
import { Button } from './Button';

type Props = {
  rotulo: string;
  filtrado: boolean;
  aoFiltrar: () => void;
  aoLimpar: () => void;
  children: ReactNode;
};

/** Os filtros só valem ao enviar, para não refazer a consulta a cada tecla. */
export function FilterBar({ rotulo, filtrado, aoFiltrar, aoLimpar, children }: Props) {
  return (
    <form
      role="search"
      aria-label={rotulo}
      className="border-divisoria rounded-painel bg-superficie mb-4 border p-4"
      onSubmit={(e) => {
        e.preventDefault();
        aoFiltrar();
      }}
    >
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">{children}</div>
      <div className="mt-4 flex flex-wrap gap-2">
        <Button type="submit">Filtrar</Button>
        {filtrado && (
          <Button variante="sutil" onClick={aoLimpar}>
            Limpar filtros
          </Button>
        )}
      </div>
    </form>
  );
}
