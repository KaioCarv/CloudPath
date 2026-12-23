import clsx from 'clsx';
import { CircleAlert, CircleCheck, Info, TriangleAlert } from 'lucide-react';
import type { ReactNode } from 'react';

const TONS = {
  erro: { Icone: CircleAlert, classe: 'border-erro bg-erro-suave text-erro' },
  alerta: { Icone: TriangleAlert, classe: 'border-alerta bg-alerta-suave text-alerta' },
  sucesso: { Icone: CircleCheck, classe: 'border-sucesso bg-sucesso-suave text-sucesso' },
  informacao: {
    Icone: Info,
    classe: 'border-primaria-forte bg-primaria-suave text-primaria-forte',
  },
};

type Props = { tom: keyof typeof TONS; children: ReactNode };

export function Alert({ tom, children }: Props) {
  const { Icone, classe } = TONS[tom];
  return (
    <div
      role={tom === 'erro' ? 'alert' : 'status'}
      className={clsx('rounded-controle flex gap-2 border p-3', classe)}
    >
      <Icone className="mt-0.5 size-5 shrink-0" aria-hidden="true" />
      <div className="min-w-0 break-words">{children}</div>
    </div>
  );
}
