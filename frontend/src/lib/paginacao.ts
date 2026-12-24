import { z } from 'zod';

export const esquemaPagina = <T extends z.ZodType>(item: T) =>
  z.object({
    itens: z.array(item),
    pagina: z.number(),
    tamanho: z.number(),
    totalItens: z.number(),
    totalPaginas: z.number(),
  });

export type Pagina<T> = {
  itens: T[];
  pagina: number;
  tamanho: number;
  totalItens: number;
  totalPaginas: number;
};

/** Na URL a página começa em um; valor inválido volta à primeira. */
export function lerPagina(valor: string | null) {
  const numero = Number(valor);
  return Number.isInteger(numero) && numero >= 1 && numero <= 100_000 ? numero - 1 : 0;
}
