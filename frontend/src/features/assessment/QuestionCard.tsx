import { zodResolver } from '@hookform/resolvers/zod';
import { useEffect, useRef } from 'react';
import { useForm, useWatch } from 'react-hook-form';
import { z } from 'zod';
import { Alert } from '../../components/ui/Alert';
import { Button } from '../../components/ui/Button';
import { RadioGroup } from '../../components/ui/RadioGroup';
import { Textarea } from '../../components/ui/Textarea';
import { mostrarErrosNosCampos } from '../../lib/erros';
import type { DadosResposta, Valor } from './api';
import { NOME_VALOR } from './rotulos';

const esquema = z.object({
  // Sem escolha, o grupo de opções vale nulo.
  valor: z
    .enum(['SIM', 'NAO', 'DESCONHECIDO'])
    .nullable()
    .transform((valor, contexto) => {
      if (valor) return valor;
      contexto.addIssue('Escolha uma resposta. Se ainda não souber, use Desconhecido.');
      return z.NEVER;
    }),
  justificativa: z.string().trim().max(2000, 'Use no máximo 2.000 caracteres.'),
  evidencia: z.string().trim().max(1000, 'Use no máximo 1.000 caracteres.'),
});
type Entrada = Omit<DadosResposta, 'valor'> & { valor: Valor | null };

type Props = {
  criterio: { criterio: string; dimensao: string; pergunta: string };
  /** Resposta vigente a mostrar no formulário. */
  valor: Valor | null;
  /** Resposta dada antes de uma mudança no caminho, que deixou de valer. */
  anterior: Valor | null;
  justificativa: string | null;
  evidencia: string | null;
  /** Critérios que deixam de valer se o valor mudar. Vazio quando não se está alterando. */
  posteriores: string[];
  /** Leva o foco à pergunta: a anterior acabou de sair da tela. */
  focar: boolean;
  salvando: boolean;
  aoSalvar: (dados: DadosResposta, sair: boolean) => Promise<void>;
  aoSair: () => void;
  /** Presente ao alterar uma resposta do caminho. */
  aoCancelar?: (() => void) | undefined;
};

const lista = new Intl.ListFormat('pt-BR');

export function QuestionCard(p: Props) {
  const titulo = useRef<HTMLHeadingElement>(null);
  const { focar } = p;
  useEffect(() => {
    if (focar) titulo.current?.focus();
  }, [focar]);

  const { register, handleSubmit, formState, setError, control } = useForm<
    Entrada,
    unknown,
    DadosResposta
  >({
    resolver: zodResolver(esquema),
    defaultValues: {
      valor: p.valor,
      justificativa: p.justificativa ?? '',
      evidencia: p.evidencia ?? '',
    },
  });
  const escolhido = useWatch({ control, name: 'valor' });
  const erros = formState.errors;

  const enviar = (sair: boolean) =>
    handleSubmit(async (dados) => {
      try {
        await p.aoSalvar(dados, sair);
      } catch (erro) {
        mostrarErrosNosCampos(erro, ['valor', 'justificativa', 'evidencia'], setError);
      }
    });

  return (
    <section
      aria-labelledby={`pergunta-${p.criterio.criterio}`}
      className="border-divisoria rounded-painel bg-superficie min-w-0 border p-4 sm:p-6"
    >
      <h2
        ref={titulo}
        id={`pergunta-${p.criterio.criterio}`}
        tabIndex={-1}
        className="text-secao font-semibold"
      >
        {p.criterio.criterio} · {p.criterio.dimensao}
      </h2>
      <form noValidate className="mt-4 flex flex-col gap-5" onSubmit={(e) => void enviar(false)(e)}>
        {p.anterior && (
          <Alert tom="informacao">
            Antes da mudança no caminho, a resposta aqui era “{NOME_VALOR[p.anterior]}”. Ela não
            vale mais. Confira o texto abaixo e responda de novo.
          </Alert>
        )}
        <div>
          <RadioGroup
            legenda={p.criterio.pergunta}
            opcoes={Object.entries(NOME_VALOR).map(([valor, rotulo]) => ({ valor, rotulo }))}
            aria-describedby={erros.valor ? 'erro-valor' : undefined}
            {...register('valor')}
          />
          {erros.valor && (
            <p id="erro-valor" role="alert" className="text-erro text-pequeno">
              {erros.valor.message}
            </p>
          )}
          <details className="mt-1">
            <summary className="text-primaria-forte w-fit cursor-pointer py-1 underline">
              Como responder
            </summary>
            <ul className="text-texto-secundario mt-1 list-disc space-y-1 pl-5">
              <li>Responda pela situação atual do sistema, com o que puder ser demonstrado.</li>
              <li>
                “Desconhecido” significa que falta informação. Não equivale a “Não”: a avaliação
                fica pendente neste critério até haver uma resposta.
              </li>
              <li>Em justificativa e evidência, não inclua senhas, chaves ou dados pessoais.</li>
            </ul>
          </details>
        </div>
        {p.posteriores.length > 0 && escolhido !== p.valor && (
          <Alert tom="alerta">
            {p.posteriores.length === 1
              ? `A resposta a ${p.posteriores[0]} deixará de valer e precisará ser dada de novo.`
              : `As respostas a ${lista.format(p.posteriores)} deixarão de valer e precisarão ser dadas de novo.`}
          </Alert>
        )}
        <Textarea
          rotulo="Justificativa (opcional)"
          dica="Por que esta é a resposta."
          erro={erros.justificativa?.message}
          {...register('justificativa')}
        />
        <Textarea
          rotulo="Evidência (opcional)"
          dica="Onde isso pode ser verificado: documento, endereço ou responsável pela informação."
          rows={2}
          erro={erros.evidencia?.message}
          {...register('evidencia')}
        />
        <div className="flex flex-wrap gap-2">
          <Button type="submit" variante="primario" carregando={p.salvando}>
            {p.aoCancelar ? 'Salvar alteração' : 'Continuar'}
          </Button>
          {p.aoCancelar ? (
            <Button disabled={p.salvando} onClick={p.aoCancelar}>
              Cancelar
            </Button>
          ) : (
            <Button
              disabled={p.salvando}
              onClick={() => (formState.isDirty ? void enviar(true)() : p.aoSair())}
            >
              {formState.isDirty ? 'Salvar e sair' : 'Voltar às avaliações'}
            </Button>
          )}
        </div>
      </form>
    </section>
  );
}
