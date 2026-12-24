import type { ComponentProps } from 'react';
import { Campo, type PropsCampo } from './Campo';

type Props = ComponentProps<'input'> & PropsCampo;

export function FormField({ rotulo, dica, erro, id, className, ...resto }: Props) {
  return (
    <Campo rotulo={rotulo} erro={erro} id={id} className={className} {...(dica && { dica })}>
      {(atributos) => <input {...atributos} {...resto} />}
    </Campo>
  );
}
