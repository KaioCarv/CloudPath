import clsx from 'clsx';
import { useId, type ComponentProps } from 'react';

type Props = ComponentProps<'input'> & {
  rotulo: string;
  dica?: string;
  erro?: string | undefined;
};

export function FormField({ rotulo, dica, erro, id, className, ...resto }: Props) {
  const gerado = useId();
  const campo = id ?? gerado;
  const descricoes = [dica && `${campo}-dica`, erro && `${campo}-erro`].filter(Boolean).join(' ');
  return (
    <div className="flex flex-col gap-1.5">
      <label htmlFor={campo} className="font-medium">
        {rotulo}
      </label>
      {dica && (
        <p id={`${campo}-dica`} className="text-texto-secundario text-pequeno">
          {dica}
        </p>
      )}
      <input
        id={campo}
        className={clsx(
          'rounded-controle bg-superficie min-h-10 w-full border px-3',
          erro ? 'border-erro' : 'border-contorno',
          className,
        )}
        aria-invalid={erro ? true : undefined}
        aria-describedby={descricoes || undefined}
        {...resto}
      />
      {erro && (
        <p id={`${campo}-erro`} className="text-erro text-pequeno">
          {erro}
        </p>
      )}
    </div>
  );
}
