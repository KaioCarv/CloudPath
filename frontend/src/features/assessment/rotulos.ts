import type { Restricao, StatusAvaliacao, Valor } from './api';

export const NOME_VALOR: Record<Valor, string> = {
  SIM: 'Sim',
  NAO: 'Não',
  DESCONHECIDO: 'Desconhecido',
};

export const NOME_STATUS: Record<StatusAvaliacao, string> = {
  RASCUNHO: 'Em rascunho',
  CONCLUIDA: 'Concluída',
};

export const NOME_RESTRICAO: Record<Restricao, string> = {
  SIM: 'Sim',
  NAO: 'Não',
  NAO_VERIFICADA: 'Não verificada',
};

/** Definições da especificação, seção 8. */
export const DEFINICAO_ESTRATEGIA: Record<string, string> = {
  REHOST: 'Transferir sem mudanças significativas no código ou na arquitetura.',
  REPLATFORM: 'Adaptar plataforma ou configuração sem alterar a arquitetura central.',
  REFACTOR: 'Modificar partes do código, preservando a arquitetura central.',
  REARCHITECT: 'Redesenhar a arquitetura para aproveitar recursos nativos da nuvem.',
  REPURCHASE: 'Substituir por solução SaaS equivalente.',
  RETAIN: 'Manter o ativo no ambiente atual.',
  RETIRE: 'Descontinuar o ativo após aprovação e verificação de dependências.',
};
