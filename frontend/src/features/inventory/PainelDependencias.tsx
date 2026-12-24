import { zodResolver } from '@hookform/resolvers/zod';
import { useState } from 'react';
import { Controller, useForm, useWatch } from 'react-hook-form';
import { z } from 'zod';
import { Badge } from '../../components/ui/Badge';
import type { Coluna } from '../../components/ui/DataTable';
import { FormField } from '../../components/ui/FormField';
import { RadioGroup } from '../../components/ui/RadioGroup';
import { Select } from '../../components/ui/Select';
import { Textarea } from '../../components/ui/Textarea';
import { mostrarErrosNosCampos } from '../../lib/erros';
import {
  esquemaCriticidade,
  useDependencias,
  useSalvarDependencia,
  type Criticidade,
  type Dependencia,
  type Referencia,
} from './api';
import { DialogoItem } from './DialogoItem';
import { LinkSistema, TextoLongo } from './Elementos';
import { PainelItens } from './PainelItens';
import { NOME_CRITICIDADE, opcoes } from './rotulos';
import { SeletorSistema } from './SeletorSistema';

const COMUNS: Coluna<Dependencia>[] = [
  { titulo: 'Tipo', celula: (d) => <TextoLongo>{d.tipo}</TextoLongo> },
  { titulo: 'Criticidade', celula: (d) => NOME_CRITICIDADE[d.criticidade] },
  { titulo: 'Descrição', celula: (d) => <TextoLongo>{d.descricao}</TextoLongo> },
];

const SAIDA: Coluna<Dependencia>[] = [
  {
    titulo: 'Destino',
    celula: (d) => (
      <TextoLongo>
        {d.destino ? (
          <LinkSistema sistema={d.destino} />
        ) : (
          <>
            {d.nomeExterno} <Badge>Externo</Badge>
          </>
        )}
      </TextoLongo>
    ),
  },
  ...COMUNS,
];

const ENTRADA: Coluna<Dependencia>[] = [
  {
    titulo: 'Sistema',
    celula: (d) => (
      <TextoLongo>
        <LinkSistema sistema={d.origem} />
      </TextoLongo>
    ),
  },
  ...COMUNS,
];

const nomeDestino = (d: Dependencia) => d.destino?.nome ?? d.nomeExterno ?? '';

type Valores = {
  modo: 'INTERNO' | 'EXTERNO';
  destino: Referencia | null;
  nomeExterno: string;
  tipo: string;
  criticidade: Criticidade;
  descricao: string;
};

const esquema = z
  .object({
    modo: z.enum(['INTERNO', 'EXTERNO']),
    destino: z.object({ id: z.string(), nome: z.string() }).nullable(),
    nomeExterno: z.string().trim().max(160, 'Use no máximo 160 caracteres.'),
    tipo: z.string().trim().min(1, 'Informe o tipo.').max(80, 'Use no máximo 80 caracteres.'),
    criticidade: z.enum(esquemaCriticidade.options, 'Escolha a criticidade.'),
    descricao: z
      .string()
      .trim()
      .min(1, 'Informe a descrição.')
      .max(1000, 'Use no máximo 1.000 caracteres.'),
  })
  .refine((d) => d.modo === 'EXTERNO' || d.destino, {
    path: ['destino'],
    message: 'Escolha o sistema de destino.',
    when: () => true,
  })
  .refine((d) => d.modo === 'INTERNO' || d.nomeExterno, {
    path: ['nomeExterno'],
    message: 'Informe o nome do serviço externo.',
    when: () => true,
  });

const valores = (d: Dependencia | undefined): Partial<Valores> => ({
  modo: d && !d.destino ? 'EXTERNO' : 'INTERNO',
  destino: d?.destino ?? null,
  nomeExterno: d?.nomeExterno ?? '',
  tipo: d?.tipo ?? '',
  descricao: d?.descricao ?? '',
  ...(d && { criticidade: d.criticidade }),
});

type PropsDialogo = {
  sistemaId: string;
  item: Dependencia | undefined;
  recarregar: () => Promise<Dependencia | undefined>;
  aoFechar: () => void;
  aoSalvar: () => void;
};

function DialogoDependencia(p: PropsDialogo) {
  const [base, definirBase] = useState(p.item);
  const salvar = useSalvarDependencia(p.sistemaId, base);
  const { register, control, handleSubmit, formState, setError, reset } = useForm<Valores>({
    resolver: zodResolver(esquema),
    defaultValues: valores(base),
  });
  const modo = useWatch({ control, name: 'modo' });
  const erros = formState.errors;

  const recarregar = async () => {
    const atual = await p.recarregar();
    if (!atual) return p.aoFechar();
    salvar.reset();
    definirBase(atual);
    reset(valores(atual));
  };

  const enviar = handleSubmit(async (d) => {
    const alvo =
      d.modo === 'INTERNO' && d.destino
        ? { destinoId: d.destino.id }
        : { nomeExterno: d.nomeExterno };
    try {
      await salvar.mutateAsync({
        ...alvo,
        tipo: d.tipo,
        criticidade: d.criticidade,
        descricao: d.descricao,
      });
      p.aoSalvar();
    } catch (erro) {
      mostrarErrosNosCampos(erro, ['nomeExterno', 'tipo', 'criticidade', 'descricao'], setError);
    }
  });

  return (
    <DialogoItem
      titulo={base ? `Editar dependência: ${nomeDestino(base)}` : 'Adicionar dependência'}
      enviando={salvar.isPending}
      erro={salvar.error}
      mensagemInexistente="O registro ou o sistema de destino não existe mais. Escolha outro destino ou feche para ver a lista atual."
      aoRecarregar={() => void recarregar()}
      aoEnviar={(e) => void enviar(e)}
      aoFechar={p.aoFechar}
    >
      <RadioGroup
        legenda="Este sistema depende de"
        opcoes={[
          { valor: 'INTERNO', rotulo: 'Sistema do inventário' },
          { valor: 'EXTERNO', rotulo: 'Serviço externo' },
        ]}
        {...register('modo')}
      />
      {modo === 'EXTERNO' ? (
        <FormField
          rotulo="Nome do serviço externo"
          autoComplete="off"
          erro={erros.nomeExterno?.message}
          {...register('nomeExterno')}
        />
      ) : (
        <Controller
          control={control}
          name="destino"
          render={({ field }) => (
            <SeletorSistema
              ref={field.ref}
              valor={field.value}
              aoMudar={field.onChange}
              excetoId={p.sistemaId}
              erro={erros.destino?.message}
            />
          )}
        />
      )}
      <div className="grid gap-5 sm:grid-cols-2">
        <FormField
          rotulo="Tipo"
          dica="Ex.: API, troca de arquivos."
          autoComplete="off"
          erro={erros.tipo?.message}
          {...register('tipo')}
        />
        <Select
          rotulo="Criticidade"
          dica="Impacto se o destino parar."
          vazio="Selecione"
          opcoes={opcoes(NOME_CRITICIDADE)}
          erro={erros.criticidade?.message}
          {...register('criticidade')}
        />
      </div>
      <Textarea
        rotulo="Descrição"
        dica="O que é trocado e com que frequência. Não inclua senhas nem dados pessoais."
        erro={erros.descricao?.message}
        {...register('descricao')}
      />
    </DialogoItem>
  );
}

export function PainelDependencias({
  sistemaId,
  editavel,
}: {
  sistemaId: string;
  editavel: boolean;
}) {
  const [pagina, definirPagina] = useState(0);
  return (
    <PainelItens
      titulo="Dependências"
      descricao="O que este sistema usa para funcionar."
      vazio="Nenhuma dependência registrada."
      consulta={useDependencias(sistemaId, 'SAIDA', pagina)}
      aoMudarPagina={definirPagina}
      colunas={SAIDA}
      edicao={
        editavel
          ? {
              sistemaId,
              colecao: 'dependencias',
              rotuloAdicionar: 'Adicionar dependência',
              nome: (d) => `dependência de ${nomeDestino(d)}`,
              formulario: (p) => <DialogoDependencia sistemaId={sistemaId} {...p} />,
            }
          : undefined
      }
    />
  );
}

export function PainelDependentes({ sistemaId }: { sistemaId: string }) {
  const [pagina, definirPagina] = useState(0);
  return (
    <PainelItens
      titulo="Sistemas que dependem deste"
      descricao="Registrados na página de cada sistema. Enquanto houver algum, este não pode ser excluído."
      vazio="Nenhum sistema do inventário depende deste."
      consulta={useDependencias(sistemaId, 'ENTRADA', pagina)}
      aoMudarPagina={definirPagina}
      colunas={ENTRADA}
    />
  );
}
