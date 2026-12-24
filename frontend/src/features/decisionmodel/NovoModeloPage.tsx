import { zodResolver } from '@hookform/resolvers/zod';
import { useForm } from 'react-hook-form';
import { Link, useNavigate, useSearchParams } from 'react-router';
import { z } from 'zod';
import { Alert } from '../../components/ui/Alert';
import { Button, estiloBotao } from '../../components/ui/Button';
import { ErrorState } from '../../components/ui/Estados';
import { FormField } from '../../components/ui/FormField';
import { PageHeader } from '../../components/ui/PageHeader';
import { Select } from '../../components/ui/Select';
import { Skeleton } from '../../components/ui/Skeleton';
import { Textarea } from '../../components/ui/Textarea';
import { mensagemDeErro, mostrarErrosNosCampos, temCodigo } from '../../lib/erros';
import { useCriarModelo, useModelos, type DadosNovoModelo, type ModeloResumo } from './api';
import { VoltarAosModelos } from './Elementos';
import { camposDeIdentificacao } from './rotulos';

const esquema = z.object({
  modeloBaseId: z.string().min(1, 'Escolha o modelo de base.'),
  ...camposDeIdentificacao,
});

function Formulario({ bases, inicial }: { bases: ModeloResumo[]; inicial: string }) {
  const criar = useCriarModelo();
  const navegar = useNavigate();
  const { register, handleSubmit, formState, setError } = useForm<DadosNovoModelo>({
    resolver: zodResolver(esquema),
    defaultValues: {
      modeloBaseId: bases.some((b) => b.id === inicial) ? inicial : '',
      identificador: '',
      descricao: '',
    },
  });
  const erros = formState.errors;

  const enviar = handleSubmit(async (dados) => {
    try {
      const { id } = await criar.mutateAsync(dados);
      await navegar(`/modelos/${id}`, { replace: true, state: { aviso: 'criado' } });
    } catch (erro) {
      mostrarErrosNosCampos(erro, ['modeloBaseId', 'identificador', 'descricao'], setError);
    }
  });

  return (
    <form
      noValidate
      className="border-divisoria rounded-painel bg-superficie flex max-w-2xl flex-col gap-5 border p-4 sm:p-6"
      onSubmit={(e) => void enviar(e)}
    >
      {criar.error && !temCodigo(criar.error, 'DADOS_INVALIDOS') && (
        <Alert tom="erro">{mensagemDeErro(criar.error)}</Alert>
      )}
      <Select
        rotulo="Modelo de base"
        dica="A árvore dele será copiada para o rascunho."
        vazio="Selecione"
        opcoes={bases.map((b) => ({ valor: b.id, rotulo: b.identificador }))}
        erro={erros.modeloBaseId?.message}
        {...register('modeloBaseId')}
      />
      <FormField
        rotulo="Identificador"
        dica="Nome único desta versão, sem espaços."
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
      <div className="flex flex-wrap gap-2">
        <Button type="submit" variante="primario" carregando={criar.isPending}>
          Criar rascunho
        </Button>
        <Link to="/modelos" className={estiloBotao()}>
          Cancelar
        </Link>
      </div>
    </form>
  );
}

export function NovoModeloPage() {
  const [parametros] = useSearchParams();
  const bases = useModelos({ status: 'PUBLICADO' }, 0, 100);
  return (
    <>
      <PageHeader
        titulo="Nova versão do modelo"
        descricao="O rascunho só fica visível aos administradores até ser publicado."
        acima={<VoltarAosModelos />}
      />
      {bases.isPending && <Skeleton rotulo="Carregando modelos de base" />}
      {bases.isError && (
        <ErrorState
          titulo="Não foi possível carregar os modelos de base"
          erro={bases.error}
          aoTentarNovamente={() => void bases.refetch()}
        />
      )}
      {bases.isSuccess && (
        <Formulario bases={bases.data.itens} inicial={parametros.get('base') ?? ''} />
      )}
    </>
  );
}
