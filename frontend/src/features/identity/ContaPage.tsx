import { DescriptionList } from '../../components/ui/DescriptionList';
import { PageHeader } from '../../components/ui/PageHeader';
import { AlterarSenha } from './AlterarSenha';
import { useSessao } from './api';
import { ListaPerfis } from './DadosPessoa';

export function ContaPage() {
  const { data: sessao } = useSessao();
  if (!sessao) return null;
  return (
    <>
      <PageHeader titulo="Minha conta" descricao="Dados da sessão atual." />
      <DescriptionList
        dados={[
          ['Nome', sessao.nome],
          ['E-mail', sessao.email],
          ['Organização', sessao.organizacao.nome],
          ['Perfis', <ListaPerfis key="perfis" perfis={sessao.perfis} />],
        ]}
      />
      <AlterarSenha />
    </>
  );
}
