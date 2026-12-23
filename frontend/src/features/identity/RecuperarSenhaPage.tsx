import { zodResolver } from '@hookform/resolvers/zod';
import { useForm } from 'react-hook-form';
import { Link } from 'react-router';
import { z } from 'zod';
import { Alert } from '../../components/ui/Alert';
import { Button } from '../../components/ui/Button';
import { FormField } from '../../components/ui/FormField';
import { mensagemDeErro } from '../../lib/erros';
import { useSolicitarSenha } from './api';
import { PaginaPublica } from './PaginaPublica';

const esquema = z.object({
  email: z.email('Informe um e-mail válido.').max(254, 'E-mail muito longo.'),
});

export function RecuperarSenhaPage() {
  const solicitar = useSolicitarSenha();
  const { register, handleSubmit, formState } = useForm({
    resolver: zodResolver(esquema),
    defaultValues: { email: '' },
  });

  return (
    <PaginaPublica
      titulo="Recuperar senha"
      descricao="Enviaremos um link para você definir uma nova senha."
    >
      <form
        noValidate
        className="mt-6 flex flex-col gap-4"
        onSubmit={(e) => void handleSubmit((dados) => solicitar.mutate(dados))(e)}
      >
        {solicitar.isSuccess && (
          <Alert tom="sucesso">
            Se houver uma conta ativa com este e-mail, o link chegará em alguns minutos. Confira
            também a caixa de spam.
          </Alert>
        )}
        {solicitar.isError && <Alert tom="erro">{mensagemDeErro(solicitar.error)}</Alert>}
        <FormField
          rotulo="E-mail"
          type="email"
          autoComplete="username"
          erro={formState.errors.email?.message}
          {...register('email')}
        />
        <Button type="submit" variante="primario" carregando={solicitar.isPending}>
          Enviar link
        </Button>
      </form>
      <p className="mt-6">
        <Link to="/entrar" className="text-primaria-forte underline">
          Voltar para entrar
        </Link>
      </p>
    </PaginaPublica>
  );
}
