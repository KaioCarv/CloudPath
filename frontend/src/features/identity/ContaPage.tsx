import { PageHeader } from '../../components/ui/PageHeader';
import { useSessao } from './api';
import { DadosPessoa, ListaPerfis } from './DadosPessoa';

export function ContaPage() {
  const { data: sessao } = useSessao();
  if (!sessao) return null;
  return (
    <>
      <PageHeader titulo="Minha conta" descricao="Dados da sessão atual." />
      <DadosPessoa
        dados={[
          ['Nome', sessao.nome],
          ['E-mail', sessao.email],
          ['Organização', sessao.organizacao.nome],
          ['Perfis', <ListaPerfis key="perfis" perfis={sessao.perfis} />],
        ]}
      />
    </>
  );
}
