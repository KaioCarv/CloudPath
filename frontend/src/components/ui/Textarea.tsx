import clsx from 'clsx';
import type { ComponentProps } from 'react';
import { Campo, type PropsCampo } from './Campo';

type Props = ComponentProps<'textarea'> & PropsCampo;

export function Textarea({ rotulo, dica, erro, id, className, ...resto }: Props) {
  return (
    <Campo
      rotulo={rotulo}
      erro={erro}
      id={id}
      className={clsx('py-2', className)}
      {...(dica && { dica })}
    >
      {(atributos) => <textarea rows={3} {...atributos} {...resto} />}
    </Campo>
  );
}
