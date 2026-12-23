import { Link, useNavigate } from 'react-router';
import { PageHeader } from '../../components/ui/PageHeader';
import { useCriarUsuario } from './api';
import { FormularioUsuario } from './FormularioUsuario';

export function NovoUsuarioPage() {
  const criar = useCriarUsuario();
  const navegar = useNavigate();
  return (
    <>
      <PageHeader
        titulo="Novo usuário"
        descricao="A pessoa receberá um e-mail com um link para definir a própria senha."
        acima={
          <Link to="/usuarios" className="text-primaria-forte underline">
            Usuários
          </Link>
        }
      />
      <FormularioUsuario
        rotuloEnviar="Criar e convidar"
        voltarPara="/usuarios"
        enviando={criar.isPending}
        erro={criar.error}
        aoEnviar={async (dados) => {
          const { usuario, conviteEnviado } = await criar.mutateAsync(dados);
          await navegar(`/usuarios/${usuario.id}`, { replace: true, state: { conviteEnviado } });
        }}
      />
    </>
  );
}
