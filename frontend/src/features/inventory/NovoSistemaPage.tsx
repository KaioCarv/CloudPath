import { useNavigate } from 'react-router';
import { PageHeader } from '../../components/ui/PageHeader';
import { useCriarSistema } from './api';
import { VoltarAoInventario } from './Elementos';
import { FormularioSistema } from './FormularioSistema';

export function NovoSistemaPage() {
  const criar = useCriarSistema();
  const navegar = useNavigate();
  return (
    <>
      <PageHeader
        titulo="Novo sistema"
        descricao="Tecnologias e dependências são registradas depois, na página do sistema."
        acima={<VoltarAoInventario />}
      />
      <FormularioSistema
        rotuloEnviar="Cadastrar"
        voltarPara="/sistemas"
        enviando={criar.isPending}
        erro={criar.error}
        aoEnviar={async (dados) => {
          const { id } = await criar.mutateAsync(dados);
          await navegar(`/sistemas/${id}`, { replace: true, state: { aviso: 'criado' } });
        }}
      />
    </>
  );
}
