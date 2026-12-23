import { zodResolver } from '@hookform/resolvers/zod';
import type { ReactNode } from 'react';
import { useForm } from 'react-hook-form';
import { Link } from 'react-router';
import { z } from 'zod';
import { Alert } from '../../components/ui/Alert';
import { Button, estiloBotao } from '../../components/ui/Button';
import { CheckboxGroup } from '../../components/ui/CheckboxGroup';
import { FormField } from '../../components/ui/FormField';
import { mensagemDeErro, mostrarErrosNosCampos, temCodigo } from '../../lib/erros';
import { esquemaPerfil, NOME_PERFIL, type DadosUsuario, type Perfil } from './api';

const esquema = z.object({
  nome: z.string().trim().min(1, 'Informe o nome.').max(160, 'Use no máximo 160 caracteres.'),
  email: z.email('Informe um e-mail válido.').max(254, 'E-mail muito longo.'),
  perfis: z.array(esquemaPerfil).min(1, 'Escolha ao menos um perfil.'),
});

const DICA_PERFIL: Record<Perfil, string> = {
  ADMINISTRADOR: 'Gerencia usuários e versões do modelo de decisão.',
  ANALISTA: 'Cadastra sistemas e conduz avaliações.',
  GESTOR: 'Registra a revisão gerencial das avaliações.',
  PESQUISADOR: 'Conduz sessões de estudo e exporta resultados autorizados.',
};

type Props = {
  inicial?: DadosUsuario;
  rotuloEnviar: string;
  voltarPara: string;
  enviando: boolean;
  erro: Error | null;
  /** Ação oferecida junto da mensagem de erro. */
  acaoDoErro?: ReactNode;
  /** Deve rejeitar quando o servidor recusar, para que o erro chegue ao campo. */
  aoEnviar: (dados: DadosUsuario) => Promise<unknown>;
};

export function FormularioUsuario(p: Props) {
  const { register, handleSubmit, formState, setError } = useForm({
    resolver: zodResolver(esquema),
    defaultValues: p.inicial ?? { nome: '', email: '', perfis: [] },
  });
  const erroNoCampo = temCodigo(p.erro, 'EMAIL_EM_USO') || temCodigo(p.erro, 'DADOS_INVALIDOS');

  const enviar = handleSubmit(async (dados) => {
    try {
      await p.aoEnviar(dados);
    } catch (erro) {
      mostrarErrosNosCampos(erro, ['nome', 'email', 'perfis'], setError);
      if (temCodigo(erro, 'EMAIL_EM_USO')) {
        setError('email', { message: 'Este e-mail já está em uso.' }, { shouldFocus: true });
      }
    }
  });

  return (
    <form
      noValidate
      className="border-divisoria rounded-painel bg-superficie flex max-w-xl flex-col gap-5 border p-4 sm:p-6"
      onSubmit={(e) => void enviar(e)}
    >
      {p.erro && !erroNoCampo && (
        <Alert tom="erro">
          <p>{mensagemDeErro(p.erro)}</p>
          {p.acaoDoErro}
        </Alert>
      )}
      <FormField
        rotulo="Nome"
        autoComplete="off"
        erro={formState.errors.nome?.message}
        {...register('nome')}
      />
      <FormField
        rotulo="E-mail"
        type="email"
        autoComplete="off"
        erro={formState.errors.email?.message}
        {...register('email')}
      />
      <CheckboxGroup
        legenda="Perfis"
        opcoes={esquemaPerfil.options.map((v) => ({
          valor: v,
          rotulo: NOME_PERFIL[v],
          dica: DICA_PERFIL[v],
        }))}
        erro={formState.errors.perfis?.message}
        {...register('perfis')}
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
