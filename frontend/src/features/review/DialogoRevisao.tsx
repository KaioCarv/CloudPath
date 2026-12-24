import { zodResolver } from '@hookform/resolvers/zod';
import { useForm, useWatch } from 'react-hook-form';
import { z } from 'zod';
import { Alert } from '../../components/ui/Alert';
import { Button } from '../../components/ui/Button';
import { Dialog } from '../../components/ui/Dialog';
import { RadioGroup } from '../../components/ui/RadioGroup';
import { Select } from '../../components/ui/Select';
import { Textarea } from '../../components/ui/Textarea';
import { mensagemDeErro, mostrarErrosNosCampos, temCodigo } from '../../lib/erros';
import { NOME_ESTRATEGIA } from '../decisionmodel/rotulos';
import { opcoes } from '../inventory/rotulos';
import { pendenciasDoErro, useRevisar, type DadosRevisao, type Decisao } from './api';
import { nomeEstrategia, nomePreRequisito } from './Elementos';

const esquema = z
  .object({
    // Sem escolha, o grupo de opções vale nulo.
    decisao: z
      .enum(['CONFIRMA', 'DIVERGE'])
      .nullable()
      .transform((valor, contexto) => {
        if (valor) return valor;
        contexto.addIssue('Escolha se confirma ou diverge.');
        return z.NEVER;
      }),
    estrategiaAlternativa: z.string(),
    motivo: z.string().trim().max(2000, 'Use no máximo 2.000 caracteres.'),
  })
  .superRefine((d, contexto) => {
    if (d.decisao !== 'DIVERGE') return;
    const exigir = (campo: 'estrategiaAlternativa' | 'motivo', message: string) => {
      if (!d[campo]) contexto.addIssue({ code: 'custom', path: [campo], message });
    };
    exigir('estrategiaAlternativa', 'Escolha a estratégia que você aprova.');
    exigir('motivo', 'Explique por que diverge da recomendação.');
  })
  .transform((d) => ({
    ...d,
    estrategiaAlternativa: d.decisao === 'DIVERGE' ? d.estrategiaAlternativa : null,
  }));
type Entrada = { decisao: Decisao | null; estrategiaAlternativa: string; motivo: string };

function Recusa({ erro }: { erro: Error }) {
  const pendencias = pendenciasDoErro(erro);
  return (
    <Alert tom="erro">
      <p>
        {temCodigo(erro, 'CONFLITO_DE_VERSAO')
          ? 'Outra revisão foi registrada enquanto você decidia. Feche para vê-la ou envie de novo para substituí-la.'
          : `${mensagemDeErro(erro)}${pendencias.length > 0 ? ':' : ''}`}
      </p>
      {pendencias.length > 0 && (
        <ul aria-label="Pré-requisitos pendentes" className="mt-1 list-disc pl-5">
          {pendencias.map((tipo) => (
            <li key={tipo}>{nomePreRequisito({ tipo })}</li>
          ))}
        </ul>
      )}
    </Alert>
  );
}

type Props = {
  avaliacaoId: string;
  recomendada: string;
  /** Quantidade de revisões que a pessoa viu. */
  versao: number;
  aoFechar: () => void;
};

export function DialogoRevisao({ avaliacaoId, recomendada, versao, aoFechar }: Props) {
  const revisar = useRevisar(avaliacaoId);
  const { register, handleSubmit, formState, setError, control } = useForm<
    Entrada,
    unknown,
    DadosRevisao
  >({
    resolver: zodResolver(esquema),
    defaultValues: { decisao: null, estrategiaAlternativa: '', motivo: '' },
  });
  const [decisao, alternativa] = useWatch({ control, name: ['decisao', 'estrategiaAlternativa'] });
  const erros = formState.errors;
  const nome = nomeEstrategia(recomendada);

  const enviar = handleSubmit(async (dados) => {
    try {
      await revisar.mutateAsync({ ...dados, versao });
      aoFechar();
    } catch (erro) {
      mostrarErrosNosCampos(erro, ['decisao', 'estrategiaAlternativa', 'motivo'], setError);
    }
  });

  return (
    <Dialog
      titulo={versao === 0 ? 'Registrar revisão' : 'Registrar nova revisão'}
      descricao={
        versao === 0
          ? 'Registra a sua decisão, sem alterar a recomendação do modelo. Nada é migrado ou desativado.'
          : 'Passa a valer no lugar da revisão atual, que continua no histórico. Nada é migrado ou desativado.'
      }
      aoFechar={aoFechar}
      className="w-[min(36rem,calc(100vw-2rem))]"
    >
      <form noValidate className="flex flex-col gap-5" onSubmit={(e) => void enviar(e)}>
        {revisar.isError && !temCodigo(revisar.error, 'DADOS_INVALIDOS') && (
          <Recusa erro={revisar.error} />
        )}
        <div>
          <RadioGroup
            legenda={`O modelo recomenda ${nome}. Qual é a sua decisão?`}
            opcoes={[
              { valor: 'CONFIRMA', rotulo: `Confirmar ${nome}` },
              { valor: 'DIVERGE', rotulo: 'Divergir' },
            ]}
            aria-describedby={erros.decisao ? 'erro-decisao' : undefined}
            {...register('decisao')}
          />
          {erros.decisao && (
            <p id="erro-decisao" role="alert" className="text-erro text-pequeno">
              {erros.decisao.message}
            </p>
          )}
        </div>
        {decisao === 'DIVERGE' && (
          <Select
            rotulo="Estratégia aprovada"
            vazio="Selecione"
            opcoes={opcoes(NOME_ESTRATEGIA).filter((o) => o.valor !== recomendada)}
            erro={erros.estrategiaAlternativa?.message}
            {...register('estrategiaAlternativa')}
          />
        )}
        {decisao === 'DIVERGE' && alternativa === 'RETIRE' && (
          <Alert tom="informacao">
            Aprovar Retire exige o plano de desativação e a verificação das dependências,
            registrados por um analista.
          </Alert>
        )}
        <Textarea
          rotulo={decisao === 'DIVERGE' ? 'Motivo' : 'Motivo (opcional)'}
          dica="O que sustenta a decisão. Não inclua dados pessoais."
          erro={erros.motivo?.message}
          {...register('motivo')}
        />
        <div className="flex flex-wrap justify-end gap-2">
          <Button onClick={aoFechar}>Cancelar</Button>
          <Button type="submit" variante="primario" carregando={revisar.isPending}>
            Registrar revisão
          </Button>
        </div>
      </form>
    </Dialog>
  );
}
