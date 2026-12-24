import { useId, type ComponentProps } from 'react';

type Props = Omit<ComponentProps<'input'>, 'type' | 'value' | 'id'> & {
  legenda: string;
  opcoes: { valor: string; rotulo: string }[];
};

export function RadioGroup({ legenda, opcoes, ...resto }: Props) {
  const id = useId();
  return (
    <fieldset>
      <legend className="font-medium">{legenda}</legend>
      <div className="mt-1.5 flex flex-wrap gap-x-6">
        {opcoes.map((o) => (
          <div key={o.valor} className="flex min-h-10 items-center gap-2">
            <input
              {...resto}
              id={`${id}-${o.valor}`}
              type="radio"
              value={o.valor}
              className="accent-primaria size-5 shrink-0"
            />
            <label htmlFor={`${id}-${o.valor}`}>{o.rotulo}</label>
          </div>
        ))}
      </div>
    </fieldset>
  );
}
