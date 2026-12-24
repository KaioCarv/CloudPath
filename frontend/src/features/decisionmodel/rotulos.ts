import { z } from 'zod';

/** Nomes das estratégias como no artigo de origem. */
export const NOME_ESTRATEGIA: Record<string, string> = {
  REHOST: 'Rehost',
  REPLATFORM: 'Replatform',
  REFACTOR: 'Refactor',
  REARCHITECT: 'Rearchitect',
  REPURCHASE: 'Repurchase',
  RETAIN: 'Retain',
  RETIRE: 'Retire',
};

/** Campos comuns à criação e à edição, com os limites da API. */
export const camposDeIdentificacao = {
  identificador: z
    .string()
    .trim()
    .regex(
      /^[A-Za-z0-9][A-Za-z0-9._-]{2,59}$/,
      'Use de 3 a 60 caracteres: letras sem acento, números, ponto, hífen ou sublinhado.',
    ),
  descricao: z
    .string()
    .trim()
    .min(1, 'Informe a descrição.')
    .max(2000, 'Use no máximo 2.000 caracteres.'),
};
