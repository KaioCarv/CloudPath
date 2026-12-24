import { useEffect, useId, useRef, type ReactNode } from 'react';
import { NOME_ESTRATEGIA } from '../decisionmodel/rotulos';
import { DEFINICAO_ESTRATEGIA } from './rotulos';

type Props = {
  rotulo: string;
  estrategia: string;
  modelo: string;
  /** Leva o foco ao bloco: o que estava na tela acabou de sair. */
  focar: boolean;
  children: ReactNode;
};

/** Saída do modelo de decisão. A revisão do gestor e textos de IA nunca usam este bloco. */
export function BlocoRecomendacao({ rotulo, estrategia, modelo, focar, children }: Props) {
  const id = useId();
  const titulo = useRef<HTMLHeadingElement>(null);
  useEffect(() => {
    if (focar) titulo.current?.focus();
  }, [focar]);
  return (
    <section
      aria-labelledby={id}
      className="border-primaria rounded-painel bg-superficie min-w-0 border-2 p-4 sm:p-6"
    >
      <h2 ref={titulo} id={id} tabIndex={-1} className="text-primaria-forte font-medium">
        {rotulo}
      </h2>
      <p className="text-pagina mt-1 font-semibold">{NOME_ESTRATEGIA[estrategia] ?? estrategia}</p>
      <p>{DEFINICAO_ESTRATEGIA[estrategia]}</p>
      <p className="text-texto-secundario text-pequeno mt-1">Modelo {modelo}</p>
      <div className="mt-4 flex flex-col gap-4">{children}</div>
    </section>
  );
}
