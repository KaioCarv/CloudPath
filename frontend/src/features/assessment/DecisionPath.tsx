import clsx from 'clsx';
import { useId, useState } from 'react';
import { Button } from '../../components/ui/Button';
import type { Avaliacao } from './api';
import { NOME_VALOR } from './rotulos';

type Props = {
  resultado: Avaliacao['resultado'];
  /** Critério exibido ao lado do caminho. */
  atual: string | null;
  aoAlterar?: ((criterio: string) => void) | undefined;
};

/** Critérios respondidos, na ordem do motor. Em telas pequenas fica recolhido. */
export function DecisionPath({ resultado, atual, aoAlterar }: Props) {
  const id = useId();
  const [aberto, definirAberto] = useState(false);
  const { caminho, proximo } = resultado;
  const total = `${caminho.length} ${caminho.length === 1 ? 'critério respondido' : 'critérios respondidos'}`;
  return (
    <section
      aria-labelledby={`${id}-titulo`}
      className="border-divisoria rounded-painel bg-superficie border p-4 lg:self-start"
    >
      <div className="flex items-center justify-between gap-2">
        <div>
          <h2 id={`${id}-titulo`} className="text-secao font-semibold">
            Caminho
          </h2>
          <p className="text-texto-secundario text-pequeno">{total}</p>
        </div>
        {caminho.length > 0 && (
          <Button
            variante="sutil"
            className="lg:hidden"
            aria-expanded={aberto}
            aria-controls={`${id}-lista`}
            onClick={() => definirAberto(!aberto)}
          >
            {aberto ? 'Ocultar' : 'Mostrar'}
          </Button>
        )}
      </div>
      <ol id={`${id}-lista`} className={clsx('mt-3 lg:block', !aberto && 'hidden')}>
        {caminho.map((c) => (
          <li
            key={c.criterio}
            aria-current={atual === c.criterio ? 'step' : undefined}
            className={clsx(
              'flex items-center justify-between gap-2 border-l-2 py-1 pl-3',
              atual === c.criterio ? 'border-primaria' : 'border-divisoria',
            )}
          >
            <span className="min-w-0">
              <span className="font-medium">{c.criterio}</span>: {NOME_VALOR[c.resposta]}
              <span className="text-texto-secundario text-pequeno block">{c.dimensao}</span>
            </span>
            {aoAlterar && atual !== c.criterio && (
              <Button
                variante="sutil"
                aria-label={`Alterar ${c.criterio}`}
                onClick={() => {
                  definirAberto(false);
                  aoAlterar(c.criterio);
                }}
              >
                Alterar
              </Button>
            )}
          </li>
        ))}
        {proximo && (
          <li
            aria-current={atual === proximo.criterio ? 'step' : undefined}
            className={clsx(
              'border-l-2 py-1 pl-3',
              atual === proximo.criterio ? 'border-primaria' : 'border-divisoria',
            )}
          >
            <span className="font-medium">{proximo.criterio}</span>: pendente
            <span className="text-texto-secundario text-pequeno block">{proximo.dimensao}</span>
          </li>
        )}
      </ol>
    </section>
  );
}
