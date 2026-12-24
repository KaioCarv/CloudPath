import type { ComponentProps } from 'react';
import { Campo, type PropsCampo } from './Campo';

type Props = Omit<ComponentProps<'select'>, 'children'> &
  PropsCampo & {
    /** Texto da opção vazia: "Selecione" em formulário, "Todos" em filtro. */
    vazio: string;
    opcoes: { valor: string; rotulo: string }[];
  };

export function Select(p: Props) {
  const { rotulo, dica, erro, id, className, vazio, opcoes, ...resto } = p;
  return (
    <Campo rotulo={rotulo} erro={erro} id={id} className={className} {...(dica && { dica })}>
      {(atributos) => (
        <select {...atributos} {...resto}>
          <option value="">{vazio}</option>
          {opcoes.map((o) => (
            <option key={o.valor} value={o.valor}>
              {o.rotulo}
            </option>
          ))}
        </select>
      )}
    </Campo>
  );
}
