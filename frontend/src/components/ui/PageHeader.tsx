import type { ReactNode } from 'react';

type Props = { titulo: string; descricao?: ReactNode; acima?: ReactNode; acoes?: ReactNode };

export function PageHeader({ titulo, descricao, acima, acoes }: Props) {
  return (
    <header className="mb-6">
      <title>{`${titulo} · CloudPath`}</title>
      {acima && <div className="mb-4 print:hidden">{acima}</div>}
      <h1 className="text-pagina font-semibold tracking-tight break-words">{titulo}</h1>
      {descricao && <p className="text-texto-secundario mt-1">{descricao}</p>}
      {acoes && <div className="mt-4 flex flex-wrap gap-2">{acoes}</div>}
    </header>
  );
}
