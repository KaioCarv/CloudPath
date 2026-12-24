import { Alert } from '../../components/ui/Alert';
import { Badge } from '../../components/ui/Badge';
import { formatarDataHora } from '../../lib/formato';
import type { Avaliacao } from '../assessment/api';
import { NOME_ESTRATEGIA } from '../decisionmodel/rotulos';
import type { Aprovacao, PreRequisito, RegistroPreRequisito, Revisao } from './api';
import { NOME_APROVACAO, PRE_REQUISITO } from './rotulos';

const TOM = {
  AGUARDANDO_REVISAO: 'alerta',
  BLOQUEADA: 'alerta',
  CONFIRMADA: 'sucesso',
  DIVERGENTE: 'neutro',
} as const;

export const ApprovalStatus = ({ situacao }: { situacao: Aprovacao['situacao'] }) => (
  <Badge tom={TOM[situacao]}>{NOME_APROVACAO[situacao]}</Badge>
);

export const nomeEstrategia = (codigo: string) => NOME_ESTRATEGIA[codigo] ?? codigo;

/** Declaração do autor na conclusão. Só o que foi declarado como conhecido bloqueia (RN06). */
export function Restricao({ restricao }: { restricao: Avaliacao['restricao'] }) {
  if (restricao?.conhecida === 'NAO') {
    return <p>O autor declarou não conhecer restrição legal ou contratual.</p>;
  }
  if (restricao?.conhecida === 'SIM') {
    return (
      <Alert tom="alerta">
        <p className="font-medium">Restrição legal ou contratual declarada pelo autor</p>
        <p className="whitespace-pre-line">{restricao.descricao}</p>
      </Alert>
    );
  }
  return (
    <Alert tom="alerta">
      {restricao
        ? 'O autor não verificou se há restrição legal ou contratual.'
        : 'Avaliação concluída antes de existir a declaração sobre restrição legal ou contratual.'}{' '}
      Isso não bloqueia a aprovação. Confirme antes de decidir.
    </Alert>
  );
}

/** Da que vale à mais antiga. */
export function ListaDeRevisoes({
  revisoes,
  recomendada,
}: {
  revisoes: Revisao[];
  recomendada: string;
}) {
  return (
    <ol className="divide-divisoria divide-y">
      {revisoes.map((r, i) => (
        <li key={r.numero} className="break-inside-avoid py-3 first:pt-0 last:pb-0">
          <p className="text-texto-secundario text-pequeno">
            Revisão {r.numero}
            {revisoes.length > 1 && (i === 0 ? ' · vigente' : ' · substituída')}
          </p>
          <p>
            {r.decisao === 'CONFIRMA' ? 'Confirmou' : 'Divergiu e aprovou'}{' '}
            <strong className="font-semibold">
              {nomeEstrategia(r.estrategiaAlternativa ?? recomendada)}
            </strong>
          </p>
          {r.motivo && (
            <p className="mt-1 break-words whitespace-pre-line">
              <span className="text-texto-secundario">Motivo: </span>
              {r.motivo}
            </p>
          )}
          <p className="text-texto-secundario text-pequeno mt-1">
            {r.gestor.nome}, {formatarDataHora(r.revisadaEm)}
          </p>
        </li>
      ))}
    </ol>
  );
}

export function Registro({ registro: r }: { registro: RegistroPreRequisito }) {
  return (
    <div className="mt-2">
      <p className="break-words whitespace-pre-line">{r.descricao}</p>
      {r.evidencia && (
        <p className="mt-1 break-words whitespace-pre-line">
          <span className="text-texto-secundario">Evidência: </span>
          {r.evidencia}
        </p>
      )}
      <p className="text-texto-secundario text-pequeno mt-1">
        {r.responsavel.nome}, {formatarDataHora(r.registradoEm)}
      </p>
    </div>
  );
}

export function SituacaoPreRequisito({ item }: { item: PreRequisito }) {
  if (item.registros.length > 0) return <Badge tom="sucesso">Registrado</Badge>;
  return item.exigido ? <Badge tom="alerta">Pendente</Badge> : <Badge>Não exigido</Badge>;
}

export const nomePreRequisito = (item: Pick<PreRequisito, 'tipo'>) => PRE_REQUISITO[item.tipo].nome;
