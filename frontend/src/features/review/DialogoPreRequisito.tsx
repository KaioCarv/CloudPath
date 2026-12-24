import { zodResolver } from '@hookform/resolvers/zod';
import { useForm } from 'react-hook-form';
import { z } from 'zod';
import { Alert } from '../../components/ui/Alert';
import { Button } from '../../components/ui/Button';
import { Dialog } from '../../components/ui/Dialog';
import { Textarea } from '../../components/ui/Textarea';
import { mensagemDeErro, mostrarErrosNosCampos, temCodigo } from '../../lib/erros';
import type { Avaliacao } from '../assessment/api';
import { LinkSistema } from '../inventory/Elementos';
import { useRegistrarPreRequisito, type DadosPreRequisito, type PreRequisito } from './api';
import { PRE_REQUISITO } from './rotulos';

const esquema = z.object({
  descricao: z
    .string()
    .trim()
    .min(1, 'Preencha este campo.')
    .max(4000, 'Use no máximo 4.000 caracteres.'),
  evidencia: z.string().trim().max(1000, 'Use no máximo 1.000 caracteres.'),
});

function Dependentes({ avaliacao: a }: { avaliacao: Avaliacao }) {
  const { dependentes } = a.ativo;
  return (
    <div className="text-texto-secundario">
      <p>
        {dependentes.length === 0
          ? 'Na conclusão da avaliação, nenhum sistema do inventário dependia deste.'
          : 'Na conclusão da avaliação, dependiam deste sistema:'}
      </p>
      {dependentes.length > 0 && (
        <ul className="list-disc pl-5">
          {dependentes.map((d) => (
            <li key={`${d.sistemaId}-${d.tipo}-${d.descricao}`}>
              {d.nome} ({d.tipo})
            </li>
          ))}
        </ul>
      )}
      <p>
        Confira a situação atual em <LinkSistema sistema={a.sistema} />.
      </p>
    </div>
  );
}

type Props = { avaliacao: Avaliacao; item: PreRequisito; aoFechar: () => void };

/** Todo envio é um novo registro. Ao corrigir, o formulário parte do que vale. */
export function DialogoPreRequisito({ avaliacao, item, aoFechar }: Props) {
  const registrar = useRegistrarPreRequisito(avaliacao.id, item.tipo);
  const vigente = item.registros[0];
  const texto = PRE_REQUISITO[item.tipo];
  const { register, handleSubmit, formState, setError } = useForm<DadosPreRequisito>({
    resolver: zodResolver(esquema),
    defaultValues: {
      descricao: vigente?.descricao ?? '',
      evidencia: vigente?.evidencia ?? '',
    },
  });
  const enviar = handleSubmit(async (dados) => {
    try {
      await registrar.mutateAsync(dados);
      aoFechar();
    } catch (erro) {
      mostrarErrosNosCampos(erro, ['descricao', 'evidencia'], setError);
    }
  });
  return (
    <Dialog
      titulo={texto.nome}
      descricao={vigente && 'O registro anterior continua no histórico.'}
      aoFechar={aoFechar}
      className="w-[min(36rem,calc(100vw-2rem))]"
    >
      <form noValidate className="flex flex-col gap-5" onSubmit={(e) => void enviar(e)}>
        {registrar.isError && !temCodigo(registrar.error, 'DADOS_INVALIDOS') && (
          <Alert tom="erro">{mensagemDeErro(registrar.error)}</Alert>
        )}
        {item.tipo === 'VERIFICACAO_DEPENDENCIAS' && <Dependentes avaliacao={avaliacao} />}
        <Textarea
          rotulo={texto.campo}
          dica={texto.dica}
          rows={5}
          erro={formState.errors.descricao?.message}
          {...register('descricao')}
        />
        <Textarea
          rotulo="Evidência (opcional)"
          dica="Onde isso pode ser verificado. Não inclua dados pessoais."
          rows={2}
          erro={formState.errors.evidencia?.message}
          {...register('evidencia')}
        />
        <div className="flex flex-wrap justify-end gap-2">
          <Button onClick={aoFechar}>Cancelar</Button>
          <Button type="submit" variante="primario" carregando={registrar.isPending}>
            Registrar
          </Button>
        </div>
      </form>
    </Dialog>
  );
}
