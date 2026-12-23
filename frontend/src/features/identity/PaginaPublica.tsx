import type { ReactNode } from 'react';
import { Logo } from '../../components/Logo';

type Props = { titulo: string; descricao: string; children: ReactNode };

/** Moldura das telas usadas antes de entrar. */
export function PaginaPublica({ titulo, descricao, children }: Props) {
  return (
    <main className="mx-auto flex min-h-dvh max-w-sm flex-col justify-center px-4 py-10">
      <title>{`${titulo} · CloudPath`}</title>
      <Logo />
      <h1 className="text-pagina mt-8 font-semibold tracking-tight">{titulo}</h1>
      <p className="text-texto-secundario mt-1">{descricao}</p>
      {children}
    </main>
  );
}
