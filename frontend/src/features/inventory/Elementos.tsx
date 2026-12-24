import type { ReactNode } from 'react';
import { Link } from 'react-router';
import { Badge } from '../../components/ui/Badge';
import { BotaoVoltar } from '../../components/ui/BotaoVoltar';
import type { Referencia, Situacao } from './api';
import { NOME_SITUACAO } from './rotulos';

export const NaoInformado = () => <span className="text-texto-secundario">Não informado</span>;

export const SituacaoAvaliacao = ({ situacao }: { situacao: Situacao }) => (
  <Badge tom={situacao === 'AGUARDANDO_REVISAO' ? 'alerta' : 'neutro'}>
    {NOME_SITUACAO[situacao]}
  </Badge>
);

export const LinkSistema = ({ sistema }: { sistema: Referencia }) => (
  <Link
    to={`/sistemas/${sistema.id}`}
    className="text-primaria-forte font-medium break-words underline"
  >
    {sistema.nome}
  </Link>
);

export const VoltarAoInventario = () => <BotaoVoltar para="/sistemas" destino="Inventário" />;

/** Texto livre em tabela: mantém as quebras de linha e uma largura legível. */
export const TextoLongo = ({ children }: { children: ReactNode }) => (
  <div className="max-w-80 min-w-40 break-words whitespace-pre-line">{children}</div>
);
