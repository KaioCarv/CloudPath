import { zodResolver } from '@hookform/resolvers/zod';
import { useForm } from 'react-hook-form';
import { Navigate, useLocation } from 'react-router';
import { z } from 'zod';
import { Logo } from '../../components/Logo';
import { Alert } from '../../components/ui/Alert';
import { Button } from '../../components/ui/Button';
import { FormField } from '../../components/ui/FormField';
import { ApiError } from '../../lib/api';
import { useEntrar, useSessao } from './api';

const esquema = z.object({
  email: z.email('Informe um e-mail válido.').max(254, 'E-mail muito longo.'),
  senha: z.string().min(1, 'Informe a senha.').max(128, 'Senha muito longa.'),
});

function mensagemDeErro(erro: Error) {
  if (erro instanceof ApiError && erro.esperaSegundos) {
    const minutos = Math.ceil(erro.esperaSegundos / 60);
    return `Muitas tentativas. Tente novamente em ${minutos} ${minutos === 1 ? 'minuto' : 'minutos'}.`;
  }
  return erro instanceof ApiError ? erro.message : 'Não foi possível entrar. Tente novamente.';
}

export function LoginPage() {
  const { data: sessao } = useSessao();
  const entrar = useEntrar();
  const local = useLocation();
  const { register, handleSubmit, formState } = useForm({
    resolver: zodResolver(esquema),
    defaultValues: { email: '', senha: '' },
  });

  if (sessao) {
    const destino = (local.state as { destino?: string } | null)?.destino ?? '/';
    return <Navigate to={destino} replace />;
  }

  return (
    <main className="mx-auto flex min-h-dvh max-w-sm flex-col justify-center px-4 py-10">
      <title>Entrar · CloudPath</title>
      <Logo />
      <h1 className="text-pagina mt-8 font-semibold tracking-tight">Entrar</h1>
      <p className="text-texto-secundario mt-1">
        Apoio à decisão de migração de sistemas legados à nuvem.
      </p>
      <form
        noValidate
        className="mt-6 flex flex-col gap-4"
        onSubmit={(e) => void handleSubmit((dados) => entrar.mutate(dados))(e)}
      >
        {entrar.isError && <Alert tom="erro">{mensagemDeErro(entrar.error)}</Alert>}
        <FormField
          rotulo="E-mail"
          type="email"
          autoComplete="username"
          erro={formState.errors.email?.message}
          {...register('email')}
        />
        <FormField
          rotulo="Senha"
          type="password"
          autoComplete="current-password"
          erro={formState.errors.senha?.message}
          {...register('senha')}
        />
        <Button type="submit" variante="primario" carregando={entrar.isPending}>
          Entrar
        </Button>
      </form>
    </main>
  );
}
