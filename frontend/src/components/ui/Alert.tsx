import clsx from 'clsx';
import { CircleAlert, Info } from 'lucide-react';
import type { ReactNode } from 'react';

type Props = { tom: 'erro' | 'informacao'; children: ReactNode };

export function Alert({ tom, children }: Props) {
  const Icone = tom === 'erro' ? CircleAlert : Info;
  return (
    <div
      role={tom === 'erro' ? 'alert' : 'status'}
      className={clsx(
        'rounded-controle flex gap-2 border p-3',
        tom === 'erro'
          ? 'border-erro bg-erro-suave text-erro'
          : 'border-primaria-forte bg-primaria-suave text-primaria-forte',
      )}
    >
      <Icone className="mt-0.5 size-5 shrink-0" aria-hidden="true" />
      <div>{children}</div>
    </div>
  );
}
