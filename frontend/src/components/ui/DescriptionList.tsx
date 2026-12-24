import type { ReactNode } from 'react';

export function DescriptionList({ dados }: { dados: [rotulo: string, valor: ReactNode][] }) {
  return (
    <dl className="border-divisoria rounded-painel bg-superficie divide-divisoria divide-y border">
      {dados.map(([rotulo, valor]) => (
        <div key={rotulo} className="grid gap-1 px-4 py-3 sm:grid-cols-[12rem_1fr] sm:gap-4">
          <dt className="text-texto-secundario">{rotulo}</dt>
          <dd className="min-w-0 break-words whitespace-pre-line">{valor}</dd>
        </div>
      ))}
    </dl>
  );
}
