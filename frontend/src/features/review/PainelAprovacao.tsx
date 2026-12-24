import { useState } from 'react';
import { Alert } from '../../components/ui/Alert';
import { Button } from '../../components/ui/Button';
import { ErrorState } from '../../components/ui/Estados';
import { Skeleton } from '../../components/ui/Skeleton';
import type { Avaliacao } from '../assessment/api';
import { useSessao, useTemPerfil } from '../identity/api';
import { useAprovacao, type Aprovacao, type PreRequisito } from './api';
import { DialogoPreRequisito } from './DialogoPreRequisito';
import { DialogoRevisao } from './DialogoRevisao';
import {
  ApprovalStatus,
  ListaDeRevisoes,
  nomePreRequisito,
  Registro,
  Restricao,
  SituacaoPreRequisito,
} from './Elementos';
import { PRE_REQUISITO } from './rotulos';

const lista = new Intl.ListFormat('pt-BR');

function Orientacao({ avaliacao: a, aprovacao }: { avaliacao: Avaliacao; aprovacao: Aprovacao }) {
  const sessao = useSessao();
  const gestor = useTemPerfil('GESTOR');
  if (a.sistema.excluido) {
    return <p>O sistema foi excluído do inventário. Não é possível registrar revisão.</p>;
  }
  if (gestor && sessao.data?.id === a.autor.id) {
    return <p>Você é o autor desta avaliação. A revisão cabe a outro gestor.</p>;
  }
  if (aprovacao.situacao === 'BLOQUEADA') {
    const pendentes = aprovacao.preRequisitos
      .filter((p) => p.exigido && p.registros.length === 0)
      .map((p) => nomePreRequisito(p).toLowerCase());
    return (
      <Alert tom="alerta">
        Para confirmar a recomendação, falta registrar: {lista.format(pendentes)}.
      </Alert>
    );
  }
  return aprovacao.revisoes.length === 0 ? <p>Nenhum gestor revisou esta avaliação.</p> : null;
}

function ItemPreRequisito({
  avaliacao,
  item,
  podeRegistrar,
}: {
  avaliacao: Avaliacao;
  item: PreRequisito;
  podeRegistrar: boolean;
}) {
  const [editando, definirEditando] = useState(false);
  const [vigente, ...anteriores] = item.registros;
  const nome = nomePreRequisito(item);
  return (
    <li className="px-4 py-3">
      <div className="flex flex-wrap items-start justify-between gap-2">
        <div className="min-w-0">
          <h3 className="flex flex-wrap items-center gap-2 font-medium">
            {nome} <SituacaoPreRequisito item={item} />
          </h3>
          <p className="text-texto-secundario text-pequeno mt-1">
            {PRE_REQUISITO[item.tipo].quando}
          </p>
        </div>
        {podeRegistrar && (
          <Button
            aria-label={`${vigente ? 'Atualizar' : 'Registrar'}: ${nome}`}
            onClick={() => definirEditando(true)}
          >
            {vigente ? 'Atualizar' : 'Registrar'}
          </Button>
        )}
      </div>
      {vigente && <Registro registro={vigente} />}
      {anteriores.length > 0 && (
        <details className="mt-2">
          <summary className="text-primaria-forte w-fit cursor-pointer py-1 underline">
            Registros anteriores ({anteriores.length})
          </summary>
          {anteriores.map((r) => (
            <Registro key={r.registradoEm} registro={r} />
          ))}
        </details>
      )}
      {editando && (
        <DialogoPreRequisito
          avaliacao={avaliacao}
          item={item}
          aoFechar={() => definirEditando(false)}
        />
      )}
    </li>
  );
}

function Conteudo({ avaliacao: a, aprovacao }: { avaliacao: Avaliacao; aprovacao: Aprovacao }) {
  const [revisando, definirRevisando] = useState(false);
  const analista = useTemPerfil('ANALISTA') && !a.sistema.excluido;
  const recomendada = a.recomendacao?.estrategia ?? '';
  return (
    <>
      <section
        aria-labelledby="revisao"
        className="border-contorno rounded-painel bg-superficie mt-8 border p-4 sm:p-6"
      >
        <div className="flex flex-wrap items-center gap-2">
          <h2 id="revisao" className="text-secao font-semibold">
            Revisão do gestor
          </h2>
          <ApprovalStatus situacao={aprovacao.situacao} />
        </div>
        <div className="mt-4 flex flex-col gap-4">
          <Orientacao avaliacao={a} aprovacao={aprovacao} />
          {aprovacao.revisoes.length > 0 && (
            <ListaDeRevisoes revisoes={aprovacao.revisoes} recomendada={recomendada} />
          )}
          {aprovacao.podeRevisar && (
            <div>
              <Button
                variante={aprovacao.revisoes.length === 0 ? 'primario' : 'secundario'}
                onClick={() => definirRevisando(true)}
              >
                {aprovacao.revisoes.length === 0 ? 'Registrar revisão' : 'Registrar nova revisão'}
              </Button>
            </div>
          )}
        </div>
        {revisando && (
          <DialogoRevisao
            avaliacaoId={a.id}
            recomendada={recomendada}
            versao={aprovacao.versao}
            aoFechar={() => definirRevisando(false)}
          />
        )}
      </section>
      <section aria-labelledby="pre-requisitos" className="mt-8">
        <h2 id="pre-requisitos" className="text-secao mb-3 font-semibold">
          Pré-requisitos da aprovação
        </h2>
        <Restricao restricao={a.restricao} />
        <ul className="border-divisoria rounded-painel bg-superficie divide-divisoria mt-3 divide-y border">
          {aprovacao.preRequisitos.map((p) => (
            <ItemPreRequisito
              key={p.tipo}
              avaliacao={a}
              item={p}
              podeRegistrar={p.tipo === 'ANALISE_RESTRICAO' ? aprovacao.podeRevisar : analista}
            />
          ))}
        </ul>
      </section>
    </>
  );
}

/** Decisão do gestor e o que ela exige (RF12, RN05 a RN07). Fica separada da recomendação do modelo. */
export function PainelAprovacao({ avaliacao }: { avaliacao: Avaliacao }) {
  const consulta = useAprovacao(avaliacao.id);
  if (consulta.data) return <Conteudo avaliacao={avaliacao} aprovacao={consulta.data} />;
  return (
    <div className="mt-8">
      {consulta.isPending ? (
        <Skeleton rotulo="Carregando revisão" />
      ) : (
        <ErrorState
          titulo="Não foi possível carregar a revisão"
          erro={consulta.error}
          aoTentarNovamente={() => void consulta.refetch()}
        />
      )}
    </div>
  );
}
