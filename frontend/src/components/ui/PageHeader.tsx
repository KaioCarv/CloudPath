import type { ReactNode } from 'react';

type Props = { titulo: string; descricao?: ReactNode; acima?: ReactNode };

export function PageHeader({ titulo, descricao, acima }: Props) {
  return (
    <header className="mb-6">
      <title>{`${titulo} · CloudPath`}</title>
      {acima && <div className="mb-2">{acima}</div>}
      <h1 className="text-pagina font-semibold tracking-tight break-words">{titulo}</h1>
      {descricao && <p className="text-texto-secundario mt-1">{descricao}</p>}
    </header>
  );
}
