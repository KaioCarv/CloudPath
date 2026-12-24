import { useState } from 'react';
import { Link, useLocation, useNavigate, useParams } from 'react-router';
import { Alert } from '../../components/ui/Alert';
import { Button, estiloBotao } from '../../components/ui/Button';
import { ConfirmDialog } from '../../components/ui/ConfirmDialog';
import { DescriptionList } from '../../components/ui/DescriptionList';
import { PageHeader } from '../../components/ui/PageHeader';
import { mensagemDeErro } from '../../lib/erros';
import { formatarDataHora } from '../../lib/formato';
import { PainelAvaliacoes } from '../assessment/PainelAvaliacoes';
import { useTemPerfil } from '../identity/api';
import { dependentesDoErro, useExcluirSistema, type Sistema } from './api';
import { ConsultaSistema } from './ConsultaSistema';
import { LinkSistema, NaoInformado, SituacaoAvaliacao, VoltarAoInventario } from './Elementos';
import { PainelDependencias, PainelDependentes } from './PainelDependencias';
import { PainelTecnologias } from './PainelTecnologias';
import { NOME_AMBIENTE, NOME_CRITICIDADE } from './rotulos';

const AVISOS = {
  criado: 'Sistema cadastrado. Registre as tecnologias e as dependências antes de avaliar.',
  salvo: 'Alterações salvas.',
};

function RecusaDaExclusao({ erro }: { erro: Error }) {
  const dependentes = dependentesDoErro(erro);
  return (
    <>
      <p>{mensagemDeErro(erro)}</p>
      {dependentes.length > 0 && (
        <ul aria-label="Sistemas dependentes" className="mt-2 list-disc pl-5">
          {dependentes.map((s) => (
            <li key={s.id}>
              <LinkSistema sistema={s} />
            </li>
          ))}
        </ul>
      )}
    </>
  );
}

function Detalhe({ sistema }: { sistema: Sistema }) {
  const estado = useLocation().state as { aviso?: keyof typeof AVISOS } | null;
  const editavel = useTemPerfil('ANALISTA');
  const excluir = useExcluirSistema(sistema.id);
  const navegar = useNavigate();
  const [confirmando, definirConfirmando] = useState(false);

  return (
    <>
      <PageHeader
        titulo={sistema.nome}
        acima={<VoltarAoInventario />}
        acoes={
          editavel && (
            <>
              <Link to={`/sistemas/${sistema.id}/editar`} className={estiloBotao()}>
                Editar
              </Link>
              <Button
                variante="perigo"
                onClick={() => {
                  excluir.reset();
                  definirConfirmando(true);
                }}
              >
                Excluir
              </Button>
            </>
          )
        }
      />
      {estado?.aviso && (
        <div className="mb-4">
          <Alert tom="sucesso">{AVISOS[estado.aviso]}</Alert>
        </div>
      )}
      <DescriptionList
        dados={[
          ['Descrição', sistema.descricao],
          ['Arquitetura', sistema.arquitetura ?? <NaoInformado key="arquitetura" />],
          ['Ambiente', NOME_AMBIENTE[sistema.ambiente]],
          ['Criticidade', NOME_CRITICIDADE[sistema.criticidade]],
          ['Avaliação', <SituacaoAvaliacao key="situacao" situacao={sistema.situacao} />],
          ['Cadastro', formatarDataHora(sistema.criadoEm)],
          ['Última alteração', formatarDataHora(sistema.atualizadoEm)],
        ]}
      />
      <PainelAvaliacoes sistema={sistema} editavel={editavel} />
      <PainelTecnologias sistemaId={sistema.id} editavel={editavel} />
      <PainelDependencias sistemaId={sistema.id} editavel={editavel} />
      <PainelDependentes sistemaId={sistema.id} />
      <ConfirmDialog
        aberto={confirmando}
        titulo={`Excluir ${sistema.nome}?`}
        rotuloConfirmar="Excluir"
        carregando={excluir.isPending}
        erro={excluir.isError && <RecusaDaExclusao erro={excluir.error} />}
        aoConfirmar={() =>
          excluir.mutate(sistema.versao, {
            onSuccess: () =>
              void navegar('/sistemas', { replace: true, state: { excluido: sistema.nome } }),
          })
        }
        aoFechar={() => definirConfirmando(false)}
      >
        O sistema sairá do inventário e não poderá ser restaurado por aqui. O histórico é mantido no
        banco de dados.
      </ConfirmDialog>
    </>
  );
}

export function SistemaPage() {
  const { id = '' } = useParams();
  return (
    <ConsultaSistema id={id}>
      {(sistema) => <Detalhe key={sistema.id} sistema={sistema} />}
    </ConsultaSistema>
  );
}
