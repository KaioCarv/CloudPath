import clsx from 'clsx';
import { useId, type ReactNode } from 'react';

export type PropsCampo = { rotulo: string; dica?: string; erro?: string | undefined };

type Atributos = {
  id: string;
  className: string;
  'aria-invalid': true | undefined;
  'aria-describedby': string | undefined;
};

type Props = PropsCampo & {
  id?: string | undefined;
  className?: string | undefined;
  children: (atributos: Atributos) => ReactNode;
};

/** Rótulo, dica e erro associados ao controle. Base dos campos de formulário. */
export function Campo({ rotulo, dica, erro, id, className, children }: Props) {
  const gerado = useId();
  const campo = id ?? gerado;
  const descricoes = [dica && `${campo}-dica`, erro && `${campo}-erro`].filter(Boolean).join(' ');
  return (
    <div className="flex min-w-0 flex-col gap-1.5">
      <label htmlFor={campo} className="font-medium">
        {rotulo}
      </label>
      {dica && (
        <p id={`${campo}-dica`} className="text-texto-secundario text-pequeno">
          {dica}
        </p>
      )}
      {children({
        id: campo,
        className: clsx(
          'rounded-controle bg-superficie min-h-10 w-full border px-3',
          erro ? 'border-erro' : 'border-contorno',
          className,
        ),
        'aria-invalid': erro ? true : undefined,
        'aria-describedby': descricoes || undefined,
      })}
      {erro && (
        <p id={`${campo}-erro`} className="text-erro text-pequeno">
          {erro}
        </p>
      )}
    </div>
  );
}
