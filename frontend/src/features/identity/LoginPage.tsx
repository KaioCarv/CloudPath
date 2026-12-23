import { zodResolver } from '@hookform/resolvers/zod';
import { useForm } from 'react-hook-form';
import { Link, Navigate, useLocation } from 'react-router';
import { z } from 'zod';
import { Alert } from '../../components/ui/Alert';
import { Button } from '../../components/ui/Button';
import { FormField } from '../../components/ui/FormField';
import { mensagemDeErro } from '../../lib/erros';
import { useEntrar, useSessao } from './api';
import { PaginaPublica } from './PaginaPublica';

const esquema = z.object({
  email: z.email('Informe um e-mail válido.').max(254, 'E-mail muito longo.'),
  senha: z.string().min(1, 'Informe a senha.').max(128, 'Senha muito longa.'),
});

export function LoginPage() {
  const { data: sessao } = useSessao();
  const entrar = useEntrar();
  const estado = useLocation().state as { destino?: string; senhaDefinida?: boolean } | null;
  const { register, handleSubmit, formState } = useForm({
    resolver: zodResolver(esquema),
    defaultValues: { email: '', senha: '' },
  });

  if (sessao) return <Navigate to={estado?.destino ?? '/'} replace />;

  return (
    <PaginaPublica
      titulo="Entrar"
      descricao="Apoio à decisão de migração de sistemas legados à nuvem."
    >
      <form
        noValidate
        className="mt-6 flex flex-col gap-4"
        onSubmit={(e) => void handleSubmit((dados) => entrar.mutate(dados))(e)}
      >
        {estado?.senhaDefinida && entrar.isIdle && (
          <Alert tom="sucesso">Senha definida. Entre com a nova senha.</Alert>
        )}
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
      <p className="mt-6">
        <Link to="/recuperar-senha" className="text-primaria-forte underline">
          Esqueci minha senha
        </Link>
      </p>
    </PaginaPublica>
  );
}
