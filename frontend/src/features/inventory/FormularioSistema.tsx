import { zodResolver } from '@hookform/resolvers/zod';
import type { ReactNode } from 'react';
import { useForm } from 'react-hook-form';
import { Link } from 'react-router';
import { z } from 'zod';
import { Alert } from '../../components/ui/Alert';
import { Button, estiloBotao } from '../../components/ui/Button';
import { FormField } from '../../components/ui/FormField';
import { Select } from '../../components/ui/Select';
import { Textarea } from '../../components/ui/Textarea';
import { mensagemDeErro, mostrarErrosNosCampos, temCodigo } from '../../lib/erros';
import { esquemaAmbiente, esquemaCriticidade, type DadosSistema, type Sistema } from './api';
import { NOME_AMBIENTE, NOME_CRITICIDADE, opcoes } from './rotulos';

const esquema = z.object({
  nome: z.string().trim().min(1, 'Informe o nome.').max(160, 'Use no máximo 160 caracteres.'),
  descricao: z
    .string()
    .trim()
    .min(1, 'Informe a descrição.')
    .max(2000, 'Use no máximo 2.000 caracteres.'),
  arquitetura: z.string().max(500, 'Use no máximo 500 caracteres.'),
  ambiente: z.enum(esquemaAmbiente.options, 'Escolha o ambiente.'),
  criticidade: z.enum(esquemaCriticidade.options, 'Escolha a criticidade.'),
});

type Props = {
  inicial?: Sistema;
  rotuloEnviar: string;
  voltarPara: string;
  enviando: boolean;
  erro: Error | null;
  /** Ação oferecida junto da mensagem de erro. */
  acaoDoErro?: ReactNode;
  /** Deve rejeitar quando o servidor recusar, para que o erro chegue ao campo. */
  aoEnviar: (dados: DadosSistema) => Promise<unknown>;
};

export function FormularioSistema(p: Props) {
  const { register, handleSubmit, formState, setError } = useForm<DadosSistema>({
    resolver: zodResolver(esquema),
    defaultValues: {
      nome: p.inicial?.nome ?? '',
      descricao: p.inicial?.descricao ?? '',
      arquitetura: p.inicial?.arquitetura ?? '',
      // Sem escolha inicial: o valor vazio é recusado pela validação.
      ...(p.inicial && { ambiente: p.inicial.ambiente, criticidade: p.inicial.criticidade }),
    },
  });
  const erros = formState.errors;

  const enviar = handleSubmit(async (dados) => {
    try {
      await p.aoEnviar(dados);
    } catch (erro) {
      mostrarErrosNosCampos(
        erro,
        ['nome', 'descricao', 'arquitetura', 'ambiente', 'criticidade'],
        setError,
      );
    }
  });

  return (
    <form
      noValidate
      className="border-divisoria rounded-painel bg-superficie flex max-w-2xl flex-col gap-5 border p-4 sm:p-6"
      onSubmit={(e) => void enviar(e)}
    >
      {p.erro && !temCodigo(p.erro, 'DADOS_INVALIDOS') && (
        <Alert tom="erro">
          <p>{mensagemDeErro(p.erro)}</p>
          {p.acaoDoErro}
        </Alert>
      )}
      <FormField
        rotulo="Nome"
        autoComplete="off"
        erro={erros.nome?.message}
        {...register('nome')}
      />
      <div className="grid gap-5 sm:grid-cols-2">
        <Select
          rotulo="Ambiente"
          dica="Ambiente a que este cadastro se refere."
          vazio="Selecione"
          opcoes={opcoes(NOME_AMBIENTE)}
          erro={erros.ambiente?.message}
          {...register('ambiente')}
        />
        <Select
          rotulo="Criticidade"
          dica="Impacto de uma parada para a organização."
          vazio="Selecione"
          opcoes={opcoes(NOME_CRITICIDADE)}
          erro={erros.criticidade?.message}
          {...register('criticidade')}
        />
      </div>
      <Textarea
        rotulo="Descrição"
        dica="Finalidade e quem usa. Não inclua senhas, código-fonte nem dados pessoais."
        erro={erros.descricao?.message}
        {...register('descricao')}
      />
      <Textarea
        rotulo="Arquitetura (opcional)"
        dica="Ex.: cliente-servidor em duas camadas."
        rows={2}
        erro={erros.arquitetura?.message}
        {...register('arquitetura')}
      />
      <div className="flex flex-wrap gap-2">
        <Button type="submit" variante="primario" carregando={p.enviando}>
          {p.rotuloEnviar}
        </Button>
        <Link to={p.voltarPara} className={estiloBotao()}>
          Cancelar
        </Link>
      </div>
    </form>
  );
}
