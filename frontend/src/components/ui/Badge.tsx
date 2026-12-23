import clsx from 'clsx';
import type { ReactNode } from 'react';

const TONS = {
  neutro: 'border-contorno text-texto-secundario',
  sucesso: 'border-sucesso bg-sucesso-suave text-sucesso',
  alerta: 'border-alerta bg-alerta-suave text-alerta',
};

export function Badge({
  tom = 'neutro',
  children,
}: {
  tom?: keyof typeof TONS;
  children: ReactNode;
}) {
  return (
    <span
      className={clsx(
        'rounded-pleno text-pequeno inline-flex items-center border px-2 font-medium whitespace-nowrap',
        TONS[tom],
      )}
    >
      {children}
    </span>
  );
}
