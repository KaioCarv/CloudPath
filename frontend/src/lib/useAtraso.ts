import { useEffect, useState } from 'react';

/** Devolve o valor somente depois de ele ficar parado pelo tempo indicado. */
export function useAtraso<T>(valor: T, milissegundos = 300): T {
  const [atrasado, definir] = useState(valor);
  useEffect(() => {
    const espera = setTimeout(() => definir(valor), milissegundos);
    return () => clearTimeout(espera);
  }, [valor, milissegundos]);
  return atrasado;
}
