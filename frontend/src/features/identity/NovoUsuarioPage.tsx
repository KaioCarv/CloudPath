import { useNavigate } from 'react-router';
import { BotaoVoltar } from '../../components/ui/BotaoVoltar';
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
        acima={<BotaoVoltar para="/usuarios" destino="Usuários" />}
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
