import { useId, type ComponentProps } from 'react';

type Opcao = { valor: string; rotulo: string; dica?: string };

type Props = Omit<ComponentProps<'input'>, 'type' | 'value' | 'id'> & {
  legenda: string;
  opcoes: Opcao[];
  erro?: string | undefined;
};

export function CheckboxGroup({ legenda, opcoes, erro, ...resto }: Props) {
  const id = useId();
  return (
    <fieldset aria-describedby={erro ? `${id}-erro` : undefined}>
      <legend className="font-medium">{legenda}</legend>
      <div className="mt-1.5 flex flex-col">
        {opcoes.map((o) => (
          <div key={o.valor} className="flex min-h-10 items-start gap-3 py-2">
            <input
              {...resto}
              id={`${id}-${o.valor}`}
              type="checkbox"
              value={o.valor}
              aria-invalid={erro ? true : undefined}
              aria-describedby={o.dica ? `${id}-${o.valor}-dica` : undefined}
              className="accent-primaria mt-0.5 size-5 shrink-0"
            />
            <div>
              <label htmlFor={`${id}-${o.valor}`}>{o.rotulo}</label>
              {o.dica && (
                <p id={`${id}-${o.valor}-dica`} className="text-texto-secundario text-pequeno">
                  {o.dica}
                </p>
              )}
            </div>
          </div>
        ))}
      </div>
      {erro && (
        <p id={`${id}-erro`} className="text-erro text-pequeno">
          {erro}
        </p>
      )}
    </fieldset>
  );
}
