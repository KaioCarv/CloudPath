import { useState } from 'react';
import { Link, useLocation, useParams } from 'react-router';
import { Alert } from '../../components/ui/Alert';
import { Button, estiloBotao } from '../../components/ui/Button';
import { ConfirmDialog } from '../../components/ui/ConfirmDialog';
import { DescriptionList } from '../../components/ui/DescriptionList';
import { PageHeader } from '../../components/ui/PageHeader';
import { mensagemDeErro } from '../../lib/erros';
import { formatarDataHora } from '../../lib/formato';
import { useAlterarUsuario, useReenviarConvite, type Usuario } from './api';
import { ConsultaUsuario } from './ConsultaUsuario';
import { ListaPerfis, SituacaoUsuario } from './DadosPessoa';

type Estado = {
  conviteEnviado?: boolean;
  salvo?: boolean;
  conviteInvalidado?: boolean;
} | null;

function Detalhe({ usuario }: { usuario: Usuario }) {
  const estado = useLocation().state as Estado;
  const alterar = useAlterarUsuario(usuario.id);
  const convidar = useReenviarConvite(usuario.id);
  const [confirmando, definirConfirmando] = useState(false);
  const convitePendente = usuario.ativo && !usuario.senhaDefinida;

  const mudarSituacao = (ativo: boolean) => {
    convidar.reset();
    alterar.mutate(
      { versao: usuario.versao, ativo },
      { onSuccess: () => definirConfirmando(false) },
    );
  };

  const aviso = () => {
    if (convidar.isError) return <Alert tom="erro">{mensagemDeErro(convidar.error)}</Alert>;
    if (convidar.isSuccess) {
      return <Alert tom="sucesso">Novo convite enviado. O link anterior deixou de valer.</Alert>;
    }
    if (alterar.isError && !confirmando) {
      return <Alert tom="erro">{mensagemDeErro(alterar.error)}</Alert>;
    }
    if (alterar.isSuccess) {
      return (
        <Alert tom="sucesso">{usuario.ativo ? 'Usuário reativado.' : 'Usuário desativado.'}</Alert>
      );
    }
    if (estado?.conviteEnviado === true) {
      return <Alert tom="sucesso">Usuário criado. O convite foi enviado por e-mail.</Alert>;
    }
    if (estado?.conviteEnviado === false && convitePendente) {
      return (
        <Alert tom="alerta">
          Usuário criado, mas o e-mail do convite não pôde ser enviado. Use “Reenviar convite”.
        </Alert>
      );
    }
    if (estado?.conviteInvalidado && convitePendente) {
      return (
        <Alert tom="alerta">
          Alterações salvas. O convite enviado ao endereço anterior deixou de valer. Use “Reenviar
          convite”.
        </Alert>
      );
    }
    return estado?.salvo ? <Alert tom="sucesso">Alterações salvas.</Alert> : null;
  };

  return (
    <>
      <PageHeader
        titulo={usuario.nome}
        acima={
          <Link to="/usuarios" className="text-primaria-forte underline">
            Usuários
          </Link>
        }
        acoes={
          <>
            <Link to={`/usuarios/${usuario.id}/editar`} className={estiloBotao()}>
              Editar
            </Link>
            {convitePendente && (
              <Button carregando={convidar.isPending} onClick={() => convidar.mutate()}>
                Reenviar convite
              </Button>
            )}
            {usuario.ativo ? (
              <Button
                variante="perigo"
                onClick={() => {
                  alterar.reset();
                  definirConfirmando(true);
                }}
              >
                Desativar
              </Button>
            ) : (
              <Button carregando={alterar.isPending} onClick={() => mudarSituacao(true)}>
                Reativar
              </Button>
            )}
          </>
        }
      />
      <div className="mb-4 empty:hidden">{aviso()}</div>
      <DescriptionList
        dados={[
          ['E-mail', usuario.email],
          ['Perfis', <ListaPerfis key="perfis" perfis={usuario.perfis} />],
          ['Situação', <SituacaoUsuario key="situacao" usuario={usuario} />],
          ['Cadastro', formatarDataHora(usuario.criadoEm)],
        ]}
      />
      <ConfirmDialog
        aberto={confirmando}
        titulo={`Desativar ${usuario.nome}?`}
        rotuloConfirmar="Desativar"
        carregando={alterar.isPending}
        erro={alterar.isError ? mensagemDeErro(alterar.error) : undefined}
        aoConfirmar={() => mudarSituacao(false)}
        aoFechar={() => definirConfirmando(false)}
      >
        As sessões abertas serão encerradas, e a pessoa não poderá entrar até ser reativada. O
        histórico dela é mantido.
      </ConfirmDialog>
    </>
  );
}

export function UsuarioPage() {
  const { id = '' } = useParams();
  return (
    <ConsultaUsuario id={id}>
      {(usuario) => <Detalhe key={usuario.id} usuario={usuario} />}
    </ConsultaUsuario>
  );
}
