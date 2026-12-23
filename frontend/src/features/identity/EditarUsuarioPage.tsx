import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import { Button } from '../../components/ui/Button';
import { PageHeader } from '../../components/ui/PageHeader';
import { temCodigo } from '../../lib/erros';
import { useAlterarUsuario, type Usuario } from './api';
import { ConsultaUsuario } from './ConsultaUsuario';
import { FormularioUsuario } from './FormularioUsuario';

type Props = { usuario: Usuario; recarregar: () => Promise<Usuario | undefined> };

function Edicao({ usuario, recarregar }: Props) {
  // Fixa os dados de partida: uma atualização em segundo plano não pode apagar o que foi digitado.
  const [base, definirBase] = useState(usuario);
  const alterar = useAlterarUsuario(usuario.id);
  const navegar = useNavigate();
  const detalhe = `/usuarios/${usuario.id}`;

  const usarDadosAtuais = async () => {
    const atual = await recarregar();
    if (!atual) return;
    alterar.reset();
    definirBase(atual);
  };

  return (
    <>
      <PageHeader
        titulo={`Editar ${base.nome}`}
        acima={
          <Link to={detalhe} className="text-primaria-forte underline">
            {base.nome}
          </Link>
        }
      />
      <FormularioUsuario
        key={base.versao}
        inicial={base}
        rotuloEnviar="Salvar"
        voltarPara={detalhe}
        enviando={alterar.isPending}
        erro={alterar.error}
        acaoDoErro={
          temCodigo(alterar.error, 'CONFLITO_DE_VERSAO') && (
            <Button className="mt-2" onClick={() => void usarDadosAtuais()}>
              Descartar e carregar dados atuais
            </Button>
          )
        }
        aoEnviar={async ({ nome, email, perfis }) => {
          await alterar.mutateAsync({ versao: base.versao, nome, email, perfis });
          await navegar(detalhe, {
            replace: true,
            state: { salvo: true, conviteInvalidado: !base.senhaDefinida && email !== base.email },
          });
        }}
      />
    </>
  );
}

export function EditarUsuarioPage() {
  const { id = '' } = useParams();
  return (
    <ConsultaUsuario id={id}>
      {(usuario, recarregar) => (
        <Edicao key={usuario.id} usuario={usuario} recarregar={recarregar} />
      )}
    </ConsultaUsuario>
  );
}
