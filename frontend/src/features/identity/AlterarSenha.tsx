import { zodResolver } from '@hookform/resolvers/zod';
import { useId } from 'react';
import { useForm } from 'react-hook-form';
import { z } from 'zod';
import { Alert } from '../../components/ui/Alert';
import { Button } from '../../components/ui/Button';
import { FormField } from '../../components/ui/FormField';
import { mensagemDeErro, mostrarErrosNosCampos, temCodigo } from '../../lib/erros';
import { useAlterarSenha } from './api';
import { camposNovaSenha, DICA_NOVA_SENHA, senhasDiferentes, senhasIguais } from './novaSenha';

const esquema = z
  .object({ senhaAtual: z.string().min(1, 'Informe a senha atual.'), ...camposNovaSenha })
  .refine(senhasIguais, senhasDiferentes);

export function AlterarSenha() {
  const titulo = useId();
  const alterar = useAlterarSenha();
  const { register, handleSubmit, formState, setError, reset } = useForm({
    resolver: zodResolver(esquema),
    defaultValues: { senhaAtual: '', senha: '', confirmacao: '' },
  });

  return (
    <section aria-labelledby={titulo} className="mt-10 max-w-xl">
      <h2 id={titulo} className="text-secao font-semibold">
        Alterar senha
      </h2>
      <p className="text-texto-secundario mt-1">
        Suas sessões em outros navegadores serão encerradas. Se não lembra a senha atual, saia e use
        “Esqueci minha senha”.
      </p>
      <form
        noValidate
        aria-labelledby={titulo}
        className="border-divisoria rounded-painel bg-superficie mt-4 flex flex-col gap-5 border p-4 sm:p-6"
        onSubmit={(e) =>
          void handleSubmit(({ senhaAtual, senha }) =>
            alterar.mutate(
              { senhaAtual, senha },
              {
                onSuccess: () => reset(),
                onError: (erro) => mostrarErrosNosCampos(erro, ['senhaAtual', 'senha'], setError),
              },
            ),
          )(e)
        }
      >
        {alterar.isSuccess && (
          <Alert tom="sucesso">Senha alterada. As outras sessões foram encerradas.</Alert>
        )}
        {alterar.isError && !temCodigo(alterar.error, 'DADOS_INVALIDOS') && (
          <Alert tom="erro">{mensagemDeErro(alterar.error)}</Alert>
        )}
        <FormField
          rotulo="Senha atual"
          type="password"
          autoComplete="current-password"
          erro={formState.errors.senhaAtual?.message}
          {...register('senhaAtual')}
        />
        <FormField
          rotulo="Nova senha"
          dica={DICA_NOVA_SENHA}
          type="password"
          autoComplete="new-password"
          erro={formState.errors.senha?.message}
          {...register('senha')}
        />
        <FormField
          rotulo="Repita a nova senha"
          type="password"
          autoComplete="new-password"
          erro={formState.errors.confirmacao?.message}
          {...register('confirmacao')}
        />
        <Button
          type="submit"
          variante="primario"
          className="self-start"
          carregando={alterar.isPending}
        >
          Alterar senha
        </Button>
      </form>
    </section>
  );
}
