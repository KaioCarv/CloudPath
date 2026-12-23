import clsx from 'clsx';
import { LoaderCircle } from 'lucide-react';
import type { ComponentProps } from 'react';

const VARIANTES = {
  primario: 'bg-primaria text-superficie hover:bg-primaria-forte',
  secundario: 'border border-contorno bg-superficie text-texto hover:bg-fundo',
  perigo: 'border border-erro bg-superficie text-erro hover:bg-erro-suave',
  sutil: 'text-texto-secundario hover:bg-primaria-suave hover:text-primaria-forte',
};

export const estiloBotao = (variante: keyof typeof VARIANTES = 'secundario') =>
  clsx(
    'inline-flex min-h-10 items-center justify-center gap-2 rounded-controle px-4 font-medium transition-colors',
    'disabled:cursor-not-allowed disabled:opacity-60',
    VARIANTES[variante],
  );

type Props = ComponentProps<'button'> & {
  variante?: keyof typeof VARIANTES;
  carregando?: boolean;
};

export function Button({
  variante = 'secundario',
  carregando = false,
  type = 'button',
  className,
  disabled,
  children,
  ...resto
}: Props) {
  return (
    <button
      type={type}
      className={clsx(estiloBotao(variante), className)}
      disabled={disabled || carregando}
      aria-busy={carregando || undefined}
      {...resto}
    >
      {carregando && <LoaderCircle className="size-4 animate-spin" aria-hidden="true" />}
      {children}
    </button>
  );
}
