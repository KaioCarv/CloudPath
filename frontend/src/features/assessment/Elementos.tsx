import { Link } from 'react-router';
import { Badge } from '../../components/ui/Badge';
import type { AvaliacaoResumo, StatusAvaliacao } from './api';
import { NOME_STATUS } from './rotulos';

export const Status = ({ status }: { status: StatusAvaliacao }) => (
  <Badge tom={status === 'CONCLUIDA' ? 'sucesso' : 'neutro'}>{NOME_STATUS[status]}</Badge>
);

export const LinkAvaliacao = ({ id, children }: { id: string; children: string }) => (
  <Link to={`/avaliacoes/${id}`} className="text-primaria-forte font-medium break-words underline">
    {children}
  </Link>
);

export const NomeDoSistema = ({ sistema }: { sistema: AvaliacaoResumo['sistema'] }) => (
  <>
    {sistema.nome}
    {sistema.excluido && <span className="text-texto-secundario"> (excluído do inventário)</span>}
  </>
);

export const VoltarAsAvaliacoes = () => (
  <Link to="/avaliacoes" className="text-primaria-forte underline">
    Avaliações
  </Link>
);
