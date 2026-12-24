import { zodResolver } from '@hookform/resolvers/zod';
import { useState } from 'react';
import { useForm, useWatch } from 'react-hook-form';
import { z } from 'zod';
import { Button } from '../../components/ui/Button';
import { ConfirmDialog } from '../../components/ui/ConfirmDialog';
import { RadioGroup } from '../../components/ui/RadioGroup';
import { Textarea } from '../../components/ui/Textarea';
import { useConcluir, type Avaliacao, type DadosConclusao, type Restricao } from './api';
import { recusa } from './Elementos';
import { BlocoRecomendacao } from './Recomendacao';
import { NOME_RESTRICAO } from './rotulos';

const esquema = z
  .object({
    // Sem escolha, o grupo de opções vale nulo.
    restricaoConhecida: z
      .enum(['SIM', 'NAO', 'NAO_VERIFICADA'])
      .nullable()
      .transform((valor, contexto) => {
        if (valor) return valor;
        contexto.addIssue('Escolha uma opção. Se ainda não conferiu, use Não verificada.');
        return z.NEVER;
      }),
    restricaoDescricao: z.string().trim().max(2000, 'Use no máximo 2.000 caracteres.'),
  })
  .superRefine((d, contexto) => {
    if (d.restricaoConhecida === 'SIM' && !d.restricaoDescricao) {
      contexto.addIssue({
        code: 'custom',
        path: ['restricaoDescricao'],
        message: 'Descreva a restrição para que o gestor possa analisá-la.',
      });
    }
  })
  // Texto digitado antes de trocar a opção não é enviado.
  .transform((d) => (d.restricaoConhecida === 'SIM' ? d : { ...d, restricaoDescricao: '' }));
type Entrada = { restricaoConhecida: Restricao | null; restricaoDescricao: string };

type Props = { avaliacao: Avaliacao; estrategia: string; focar: boolean };

/** Caminho completo: declaração sobre restrição (D3) e confirmação. */
export function Conclusao({ avaliacao: a, estrategia, focar }: Props) {
  const concluir = useConcluir(a.id);
  const [declarado, definirDeclarado] = useState<DadosConclusao | null>(null);
  const { register, handleSubmit, formState, control } = useForm<Entrada, unknown, DadosConclusao>({
    resolver: zodResolver(esquema),
    defaultValues: { restricaoConhecida: null, restricaoDescricao: '' },
  });
  const escolhida = useWatch({ control, name: 'restricaoConhecida' });
  const erros = formState.errors;
  return (
    <BlocoRecomendacao
      rotulo="Caminho completo. O modelo indica:"
      estrategia={estrategia}
      modelo={a.modelo.identificador}
      focar={focar}
    >
      <p>
        Confira as respostas do caminho. A recomendação só será registrada quando você concluir a
        avaliação.
      </p>
      <form
        noValidate
        className="flex flex-col gap-5"
        onSubmit={(e) =>
          void handleSubmit((dados) => {
            concluir.reset();
            definirDeclarado(dados);
          })(e)
        }
      >
        <div>
          <RadioGroup
            legenda="Você conhece alguma restrição legal ou contratual que afete a decisão sobre este sistema?"
            opcoes={Object.entries(NOME_RESTRICAO).map(([valor, rotulo]) => ({ valor, rotulo }))}
            aria-describedby={
              erros.restricaoConhecida ? 'dica-restricao erro-restricao' : 'dica-restricao'
            }
            {...register('restricaoConhecida')}
          />
          <p id="dica-restricao" className="text-texto-secundario text-pequeno">
            Não muda a recomendação do modelo. Se houver restrição, a aprovação ficará bloqueada até
            a análise do gestor.
          </p>
          {erros.restricaoConhecida && (
            <p id="erro-restricao" role="alert" className="text-erro text-pequeno">
              {erros.restricaoConhecida.message}
            </p>
          )}
        </div>
        {escolhida === 'SIM' && (
          <Textarea
            rotulo="Qual é a restrição"
            dica="Lei, norma, licença ou contrato, e o que ele impede. Não inclua dados pessoais."
            erro={erros.restricaoDescricao?.message}
            {...register('restricaoDescricao')}
          />
        )}
        <div>
          <Button type="submit" variante="primario">
            Concluir avaliação
          </Button>
        </div>
      </form>
      <ConfirmDialog
        aberto={declarado !== null}
        titulo="Concluir a avaliação?"
        rotuloConfirmar="Concluir"
        carregando={concluir.isPending}
        erro={concluir.isError ? recusa(concluir.error) : undefined}
        aoConfirmar={() => declarado && concluir.mutate({ ...declarado, versao: a.versao })}
        aoFechar={() => definirDeclarado(null)}
      >
        As respostas, a recomendação e a declaração sobre restrições não poderão mais ser alteradas.
        Para mudar algo depois, será preciso fazer outra avaliação do sistema.
      </ConfirmDialog>
    </BlocoRecomendacao>
  );
}
