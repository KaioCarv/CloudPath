import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import { Alert } from '../../components/ui/Alert';
import { estiloBotao } from '../../components/ui/Button';
import { DescriptionList } from '../../components/ui/DescriptionList';
import { EmptyState, ErrorState } from '../../components/ui/Estados';
import { PageHeader } from '../../components/ui/PageHeader';
import { Skeleton } from '../../components/ui/Skeleton';
import { ApiError } from '../../lib/api';
import { temCodigo } from '../../lib/erros';
import { formatarDataHora } from '../../lib/formato';
import { LinkModelo } from '../decisionmodel/Elementos';
import { LinkSistema } from '../inventory/Elementos';
import { PainelAprovacao } from '../review/PainelAprovacao';
import { useAvaliacao, useResponder, type Avaliacao, type DadosResposta } from './api';
import { Conclusao } from './Conclusao';
import { DecisionPath } from './DecisionPath';
import { NomeDoSistema, recusa, Status, VoltarAsAvaliacoes } from './Elementos';
import { RespostasDoCaminho } from './EvidenceBlock';
import { QuestionCard } from './QuestionCard';
import { BlocoRecomendacao } from './Recomendacao';

function Cabecalho({ avaliacao: a }: { avaliacao: Avaliacao }) {
  // Ao responder, os dados ficam em uma linha para a pergunta aparecer logo.
  if (a.editavel) {
    return (
      <PageHeader
        titulo={`Avaliação de ${a.sistema.nome}`}
        acima={<VoltarAsAvaliacoes />}
        descricao={
          <>
            Modelo <LinkModelo modelo={a.modelo} /> · Rascunho salvo em{' '}
            {formatarDataHora(a.atualizadaEm)} ·{' '}
            <Link to={`/sistemas/${a.sistema.id}`} className="text-primaria-forte underline">
              Ver sistema
            </Link>
          </>
        }
      />
    );
  }
  return (
    <>
      <PageHeader
        titulo={`Avaliação de ${a.sistema.nome}`}
        acima={<VoltarAsAvaliacoes />}
        acoes={
          a.status === 'CONCLUIDA' && (
            <>
              <Link to={`/avaliacoes/${a.id}/relatorio`} className={estiloBotao()}>
                Relatório
              </Link>
              <Link to={`/avaliacoes/${a.id}/comparar`} className={estiloBotao()}>
                Comparar
              </Link>
            </>
          )
        }
      />
      <DescriptionList
        dados={[
          ['Situação', <Status key="status" status={a.status} />],
          [
            'Sistema',
            a.sistema.excluido ? (
              <NomeDoSistema key="sistema" sistema={a.sistema} />
            ) : (
              <LinkSistema key="sistema" sistema={a.sistema} />
            ),
          ],
          ['Modelo', <LinkModelo key="modelo" modelo={a.modelo} />],
          ['Autor', a.autor.nome],
          ['Início', formatarDataHora(a.criadaEm)],
          a.concluidaEm
            ? ['Conclusão', formatarDataHora(a.concluidaEm)]
            : ['Último salvamento', formatarDataHora(a.atualizadaEm)],
        ]}
      />
    </>
  );
}

function Concluida({ avaliacao: a, focar }: { avaliacao: Avaliacao; focar: boolean }) {
  if (!a.recomendacao) return null;
  return (
    <div className="mt-6">
      <BlocoRecomendacao
        rotulo="Recomendação do modelo"
        estrategia={a.recomendacao.estrategia}
        modelo={a.modelo.identificador}
        focar={focar}
      >
        <p>{a.recomendacao.justificativa}</p>
        <p className="text-texto-secundario">
          Esta não é uma decisão. A recomendação depende da revisão do gestor e da análise de riscos
          e restrições.
        </p>
      </BlocoRecomendacao>
      <PainelAprovacao avaliacao={a} />
      <RespostasDoCaminho caminho={a.resultado.caminho} />
    </div>
  );
}

function SomenteLeitura({ avaliacao: a }: { avaliacao: Avaliacao }) {
  const { proximo } = a.resultado;
  return (
    <div className="mt-6">
      <Alert tom="informacao">
        {a.sistema.excluido
          ? 'O sistema foi excluído do inventário. Este rascunho não pode mais ser alterado nem concluído.'
          : `Rascunho em andamento. Só ${a.autor.nome} pode responder e concluir.`}
        {proximo && ` Critério pendente: ${proximo.criterio}, ${proximo.dimensao}.`}
      </Alert>
      <RespostasDoCaminho caminho={a.resultado.caminho} />
    </div>
  );
}

function Questionario({ avaliacao: a }: { avaliacao: Avaliacao }) {
  const responder = useResponder(a.id);
  const navegar = useNavigate();
  const [escolhido, definirEscolhido] = useState<string | null>(null);
  const [interagiu, definirInteragiu] = useState(false);
  const { caminho, proximo, estrategia } = a.resultado;
  // O critério pode sair do caminho se a avaliação mudar em outra janela.
  const indice = caminho.findIndex((c) => c.criterio === escolhido);
  const alterando = caminho[indice];

  const salvar = async (criterio: string, dados: DadosResposta, sair: boolean) => {
    await responder.mutateAsync({ ...dados, criterio, versao: a.versao });
    if (sair) return navegar('/avaliacoes');
    definirInteragiu(true);
    definirEscolhido(null);
  };
  const trocar = (criterio: string | null) => {
    responder.reset();
    definirInteragiu(true);
    definirEscolhido(criterio);
  };

  const comuns = {
    focar: interagiu,
    salvando: responder.isPending,
    aoSair: () => void navegar('/avaliacoes'),
  };

  return (
    <>
      {a.ativoAlterado && (
        <div className="mt-4">
          <Alert tom="alerta">
            O cadastro do sistema, suas tecnologias ou dependências mudaram desde o início desta
            avaliação. Confira se as respostas continuam corretas. A conclusão guardará os dados
            atuais.
          </Alert>
        </div>
      )}
      {responder.isError && !temCodigo(responder.error, 'DADOS_INVALIDOS') && (
        <div className="mt-4">
          <Alert tom="erro">{recusa(responder.error)}</Alert>
        </div>
      )}
      <div className="mt-4 grid gap-4 lg:grid-cols-[17rem_minmax(0,1fr)]">
        <DecisionPath
          resultado={a.resultado}
          atual={alterando?.criterio ?? proximo?.criterio ?? null}
          aoAlterar={trocar}
        />
        {alterando ? (
          <QuestionCard
            {...comuns}
            key={`alterar-${alterando.criterio}`}
            criterio={alterando}
            valor={alterando.resposta}
            anterior={null}
            justificativa={alterando.justificativa}
            evidencia={alterando.evidencia}
            posteriores={[
              ...caminho.slice(indice + 1).map((c) => c.criterio),
              ...(proximo?.registro && !proximo.registro.invalidada ? [proximo.criterio] : []),
            ]}
            aoSalvar={(dados, sair) => salvar(alterando.criterio, dados, sair)}
            aoCancelar={() => trocar(null)}
          />
        ) : (
          proximo && (
            <div className="flex min-w-0 flex-col gap-4">
              {proximo.registro?.valor === 'DESCONHECIDO' && !proximo.registro.invalidada && (
                <Alert tom="alerta">
                  {`${proximo.criterio} está como “Desconhecido”. A avaliação está salva e pendente: sem essa resposta, não há recomendação.`}
                </Alert>
              )}
              <QuestionCard
                {...comuns}
                key={`${proximo.criterio}-${proximo.registro?.respondidaEm ?? ''}`}
                criterio={proximo}
                valor={
                  proximo.registro && !proximo.registro.invalidada ? proximo.registro.valor : null
                }
                anterior={proximo.registro?.invalidada ? proximo.registro.valor : null}
                justificativa={proximo.registro?.justificativa ?? null}
                evidencia={proximo.registro?.evidencia ?? null}
                posteriores={[]}
                aoSalvar={(dados, sair) => salvar(proximo.criterio, dados, sair)}
              />
            </div>
          )
        )}
        {!alterando && estrategia && (
          <Conclusao avaliacao={a} estrategia={estrategia} focar={interagiu} />
        )}
      </div>
      {!alterando && estrategia && <RespostasDoCaminho caminho={caminho} />}
    </>
  );
}

function Conteudo({ avaliacao: a }: { avaliacao: Avaliacao }) {
  const [statusInicial] = useState(a.status);
  if (a.status === 'CONCLUIDA') {
    return <Concluida avaliacao={a} focar={statusInicial === 'RASCUNHO'} />;
  }
  return a.editavel ? <Questionario avaliacao={a} /> : <SomenteLeitura avaliacao={a} />;
}

export function AvaliacaoPage() {
  const { id = '' } = useParams();
  const consulta = useAvaliacao(id);
  const inexistente =
    consulta.error instanceof ApiError && [400, 404].includes(consulta.error.status);
  const a = consulta.data;
  if (a && !inexistente) {
    return (
      <div key={a.id}>
        <Cabecalho avaliacao={a} />
        <Conteudo avaliacao={a} />
      </div>
    );
  }
  return (
    <>
      <PageHeader titulo="Avaliação" acima={<VoltarAsAvaliacoes />} />
      {consulta.isPending && <Skeleton linhas={5} rotulo="Carregando avaliação" />}
      {inexistente && (
        <EmptyState titulo="Avaliação não encontrada">
          Verifique o endereço ou volte à lista de avaliações.
        </EmptyState>
      )}
      {consulta.isError && !inexistente && (
        <ErrorState
          titulo="Não foi possível carregar a avaliação"
          erro={consulta.error}
          aoTentarNovamente={() => void consulta.refetch()}
        />
      )}
    </>
  );
}
