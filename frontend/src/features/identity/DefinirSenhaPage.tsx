import { zodResolver } from '@hookform/resolvers/zod';
import { useForm } from 'react-hook-form';
import { Link, useLocation, useNavigate } from 'react-router';
import { z } from 'zod';
import { Alert } from '../../components/ui/Alert';
import { Button } from '../../components/ui/Button';
import { FormField } from '../../components/ui/FormField';
import { mensagemDeErro, mostrarErrosNosCampos, temCodigo } from '../../lib/erros';
import { useDefinirSenha } from './api';
import { PaginaPublica } from './PaginaPublica';

const esquema = z
  .object({
    senha: z
      .string()
      .min(12, 'Use ao menos 12 caracteres.')
      .max(128, 'Use no máximo 128 caracteres.'),
    confirmacao: z.string(),
  })
  .refine((d) => d.senha === d.confirmacao, {
    path: ['confirmacao'],
    message: 'As senhas não são iguais.',
  });

function LinkInvalido() {
  return (
    <Alert tom="erro">
      Este link está incompleto, expirou ou já foi usado.{' '}
      <Link to="/recuperar-senha" className="underline">
        Peça um novo link
      </Link>
      .
    </Alert>
  );
}

export function DefinirSenhaPage() {
  // O token vem no fragmento, que o navegador não envia ao servidor.
  const token = useLocation().hash.slice(1);
  const navegar = useNavigate();
  const definir = useDefinirSenha();
  const { register, handleSubmit, formState, setError } = useForm({
    resolver: zodResolver(esquema),
    defaultValues: { senha: '', confirmacao: '' },
  });
  const linkInvalido = !token || temCodigo(definir.error, 'LINK_INVALIDO');
  const erroNoCampo = temCodigo(definir.error, 'DADOS_INVALIDOS');

  return (
    <PaginaPublica titulo="Definir senha" descricao="Crie a senha que você usará para entrar.">
      <div className="mt-6 flex flex-col gap-4">
        {linkInvalido && <LinkInvalido />}
        {definir.isError && !linkInvalido && !erroNoCampo && (
          <Alert tom="erro">{mensagemDeErro(definir.error)}</Alert>
        )}
        {token && (
          <form
            noValidate
            className="flex flex-col gap-4"
            onSubmit={(e) =>
              void handleSubmit(({ senha }) =>
                definir.mutate(
                  { token, senha },
                  {
                    onSuccess: () =>
                      void navegar('/entrar', { replace: true, state: { senhaDefinida: true } }),
                    onError: (erro) => mostrarErrosNosCampos(erro, ['senha'], setError),
                  },
                ),
              )(e)
            }
          >
            <FormField
              rotulo="Nova senha"
              dica="Ao menos 12 caracteres. Uma frase fácil de lembrar funciona bem."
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
            <Button type="submit" variante="primario" carregando={definir.isPending}>
              Definir senha
            </Button>
          </form>
        )}
      </div>
    </PaginaPublica>
  );
}
