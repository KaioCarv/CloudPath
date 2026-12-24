import { Link } from 'react-router';
import { Badge } from '../../components/ui/Badge';
import { BotaoVoltar } from '../../components/ui/BotaoVoltar';
import { mensagemDeErro, temCodigo } from '../../lib/erros';
import type { AvaliacaoResumo, StatusAvaliacao } from './api';
import { NOME_STATUS } from './rotulos';

export const recusa = (erro: Error) =>
  temCodigo(erro, 'CONFLITO_DE_VERSAO')
    ? 'A avaliação mudou em outra janela. Os dados abaixo já são os atuais: confira e envie de novo.'
    : mensagemDeErro(erro);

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

export const VoltarAsAvaliacoes = () => <BotaoVoltar para="/avaliacoes" destino="Avaliações" />;
