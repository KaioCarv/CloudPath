import { zodResolver } from '@hookform/resolvers/zod';
import { useRef, type ReactNode } from 'react';
import { useFieldArray, useForm, useWatch } from 'react-hook-form';
import { Link } from 'react-router';
import { z } from 'zod';
import { Alert } from '../../components/ui/Alert';
import { Button, estiloBotao } from '../../components/ui/Button';
import { FormField } from '../../components/ui/FormField';
import { Select } from '../../components/ui/Select';
import { Textarea } from '../../components/ui/Textarea';
import { mensagemDeErro, mostrarErrosNosCampos, temCodigo } from '../../lib/erros';
import type { AlteracaoModelo, Modelo } from './api';
import { camposDeIdentificacao, NOME_ESTRATEGIA } from './rotulos';

const MAXIMO_DE_CRITERIOS = 50;

const texto = (vazio: string, maximo: number) =>
  z.string().trim().min(1, vazio).max(maximo, `Use no máximo ${maximo} caracteres.`);

/** A árvore pode ficar incompleta no rascunho: quem decide se ela é válida é o servidor. */
const esquema = z.object({
  ...camposDeIdentificacao,
  arvore: z.object({
    inicial: z.string(),
    criterios: z.array(
      z.object({
        codigo: z.string(),
        dimensao: texto('Informe a dimensão.', 80),
        pergunta: texto('Informe a pergunta.', 500),
        sim: z.string(),
        nao: z.string(),
      }),
    ),
  }),
});
type Valores = z.infer<typeof esquema>;

const ESTRATEGIAS = Object.entries(NOME_ESTRATEGIA).map(([valor, rotulo]) => ({ valor, rotulo }));

type Props = {
  inicial: Modelo;
  voltarPara: string;
  enviando: boolean;
  erro: Error | null;
  acaoDoErro?: ReactNode;
  /** Deve rejeitar quando o servidor recusar, para que o erro chegue ao campo. */
  aoEnviar: (dados: Omit<AlteracaoModelo, 'versao'>) => Promise<unknown>;
};

export function FormularioModelo(p: Props) {
  const { identificador, descricao, arvore } = p.inicial;
  const { register, control, handleSubmit, formState, setError, setValue, getValues } =
    useForm<Valores>({
      resolver: zodResolver(esquema),
      defaultValues: {
        identificador,
        descricao,
        arvore: {
          inicial: arvore.inicial ?? '',
          criterios: arvore.criterios.map((c) => ({ ...c, sim: c.sim ?? '', nao: c.nao ?? '' })),
        },
      },
    });
  const { fields, append, remove } = useFieldArray({ control, name: 'arvore.criterios' });
  const criterios = useWatch({ control, name: 'arvore.criterios' });
  const titulo = useRef<HTMLHeadingElement>(null);
  const erros = formState.errors;

  const opcoesDeCriterio = fields.map((c, i) => ({
    valor: c.codigo,
    rotulo: [c.codigo, criterios[i]?.dimensao].filter(Boolean).join(' · '),
  }));
  const destinos = [...opcoesDeCriterio, ...ESTRATEGIAS];
  const proximoNumero = Math.max(0, ...fields.map((c) => Number(c.codigo.slice(2)))) + 1;

  const adicionar = () =>
    append(
      { codigo: `DC${proximoNumero}`, dimensao: '', pergunta: '', sim: '', nao: '' },
      { focusName: `arvore.criterios.${fields.length}.dimensao` },
    );

  /** Quem apontava para o critério removido volta a "Não definido". */
  const remover = (posicao: number, codigo: string) => {
    getValues('arvore.criterios').forEach((c, i) => {
      if (c.sim === codigo) setValue(`arvore.criterios.${i}.sim`, '');
      if (c.nao === codigo) setValue(`arvore.criterios.${i}.nao`, '');
    });
    if (getValues('arvore.inicial') === codigo) setValue('arvore.inicial', '');
    remove(posicao);
    titulo.current?.focus();
  };

  const enviar = handleSubmit(async (dados) => {
    try {
      await p.aoEnviar({
        ...dados,
        arvore: {
          inicial: dados.arvore.inicial || null,
          criterios: dados.arvore.criterios.map((c) => ({
            ...c,
            sim: c.sim || null,
            nao: c.nao || null,
          })),
        },
      });
    } catch (erro) {
      mostrarErrosNosCampos(
        erro,
        [
          'identificador',
          'descricao',
          'arvore.inicial',
          ...dados.arvore.criterios.flatMap((_, i) =>
            (['dimensao', 'pergunta', 'sim', 'nao'] as const).map(
              (campo) => `arvore.criterios.${i}.${campo}` as const,
            ),
          ),
        ],
        setError,
      );
    }
  });

  return (
    <form noValidate className="flex flex-col gap-6" onSubmit={(e) => void enviar(e)}>
      {p.erro && !temCodigo(p.erro, 'DADOS_INVALIDOS') && (
        <Alert tom="erro">
          <p>{mensagemDeErro(p.erro)}</p>
          {p.acaoDoErro}
        </Alert>
      )}
      <div className="border-divisoria rounded-painel bg-superficie flex flex-col gap-5 border p-4 sm:p-6">
        <FormField
          rotulo="Identificador"
          autoComplete="off"
          erro={erros.identificador?.message}
          {...register('identificador')}
        />
        <Textarea
          rotulo="Descrição"
          dica="O que muda em relação à base e em que fonte a mudança se apoia."
          erro={erros.descricao?.message}
          {...register('descricao')}
        />
        <Select
          rotulo="Critério inicial"
          vazio="Não definido"
          opcoes={opcoesDeCriterio}
          erro={erros.arvore?.inicial?.message}
          {...register('arvore.inicial')}
        />
      </div>

      <section aria-labelledby="criterios" className="flex flex-col gap-4">
        <h2 ref={titulo} id="criterios" tabIndex={-1} className="text-secao font-semibold">
          Critérios
        </h2>
        {fields.map((c, i) => {
          const errosDoCriterio = erros.arvore?.criterios?.[i];
          return (
            <fieldset
              key={c.id}
              className="border-divisoria rounded-painel bg-superficie min-w-0 border p-4 sm:p-6"
            >
              <legend className="sr-only">{c.codigo}</legend>
              <div className="mb-3 flex items-center justify-between gap-3">
                <h3 className="font-semibold">{c.codigo}</h3>
                <Button
                  variante="sutil"
                  aria-label={`Remover ${c.codigo}`}
                  onClick={() => remover(i, c.codigo)}
                >
                  Remover
                </Button>
              </div>
              <div className="flex flex-col gap-5">
                <FormField
                  rotulo="Dimensão"
                  autoComplete="off"
                  erro={errosDoCriterio?.dimensao?.message}
                  {...register(`arvore.criterios.${i}.dimensao`)}
                />
                <FormField
                  rotulo="Pergunta"
                  autoComplete="off"
                  erro={errosDoCriterio?.pergunta?.message}
                  {...register(`arvore.criterios.${i}.pergunta`)}
                />
                <div className="grid gap-5 sm:grid-cols-2">
                  <Select
                    rotulo="Se sim"
                    vazio="Não definido"
                    opcoes={destinos}
                    erro={errosDoCriterio?.sim?.message}
                    {...register(`arvore.criterios.${i}.sim`)}
                  />
                  <Select
                    rotulo="Se não"
                    vazio="Não definido"
                    opcoes={destinos}
                    erro={errosDoCriterio?.nao?.message}
                    {...register(`arvore.criterios.${i}.nao`)}
                  />
                </div>
              </div>
            </fieldset>
          );
        })}
        <div>
          <Button
            disabled={fields.length >= MAXIMO_DE_CRITERIOS || proximoNumero > 999}
            onClick={adicionar}
          >
            Adicionar critério
          </Button>
        </div>
      </section>

      <div className="flex flex-wrap gap-2">
        <Button type="submit" variante="primario" carregando={p.enviando}>
          Salvar rascunho
        </Button>
        <Link to={p.voltarPara} className={estiloBotao()}>
          Cancelar
        </Link>
      </div>
    </form>
  );
}
