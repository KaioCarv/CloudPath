import clsx from 'clsx';
import { useId, type ComponentProps } from 'react';

type Props = ComponentProps<'input'> & { rotulo: string; erro?: string | undefined };

export function FormField({ rotulo, erro, id, className, ...resto }: Props) {
  const gerado = useId();
  const campo = id ?? gerado;
  const idErro = `${campo}-erro`;
  return (
    <div className="flex flex-col gap-1.5">
      <label htmlFor={campo} className="font-medium">
        {rotulo}
      </label>
      <input
        id={campo}
        className={clsx(
          'rounded-controle bg-superficie min-h-10 w-full border px-3',
          erro ? 'border-erro' : 'border-contorno',
          className,
        )}
        aria-invalid={erro ? true : undefined}
        aria-describedby={erro ? idErro : undefined}
        {...resto}
      />
      {erro && (
        <p id={idErro} className="text-erro text-pequeno">
          {erro}
        </p>
      )}
    </div>
  );
}
