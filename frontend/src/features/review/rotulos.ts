import type { Aprovacao, TipoPreRequisito } from './api';

export const NOME_APROVACAO: Record<Aprovacao['situacao'], string> = {
  AGUARDANDO_REVISAO: 'Aguardando revisão',
  BLOQUEADA: 'Bloqueada por pendência',
  CONFIRMADA: 'Recomendação confirmada',
  DIVERGENTE: 'Gestor divergiu',
};

export const PRE_REQUISITO: Record<
  TipoPreRequisito,
  { nome: string; quando: string; campo: string; dica: string }
> = {
  ANALISE_RESTRICAO: {
    nome: 'Análise da restrição',
    quando: 'Exigida quando há restrição legal ou contratual conhecida. Cabe ao gestor.',
    campo: 'Parecer',
    dica: 'O que a restrição permite ou impede e a conclusão da análise.',
  },
  PLANO_DESATIVACAO: {
    nome: 'Plano de desativação',
    quando: 'Exigido para aprovar Retire. Cabe ao analista.',
    campo: 'Plano',
    dica: 'O plano em si ou a referência ao documento que o contém.',
  },
  VERIFICACAO_DEPENDENCIAS: {
    nome: 'Verificação das dependências',
    quando: 'Exigida para aprovar Retire. Cabe ao analista.',
    campo: 'Resultado da verificação',
    dica: 'O que foi conferido e o que acontece com quem depende deste sistema.',
  },
};
