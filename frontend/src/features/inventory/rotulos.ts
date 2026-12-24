import type { Ambiente, Criticidade, Situacao } from './api';

export const NOME_AMBIENTE: Record<Ambiente, string> = {
  DESENVOLVIMENTO: 'Desenvolvimento',
  HOMOLOGACAO: 'Homologação',
  PRODUCAO: 'Produção',
};

export const NOME_CRITICIDADE: Record<Criticidade, string> = {
  BAIXA: 'Baixa',
  MEDIA: 'Média',
  ALTA: 'Alta',
  CRITICA: 'Crítica',
};

export const NOME_SITUACAO: Record<Situacao, string> = {
  SEM_AVALIACAO: 'Sem avaliação',
  EM_RASCUNHO: 'Em rascunho',
  AGUARDANDO_REVISAO: 'Aguardando revisão',
  REVISADA: 'Revisada',
};

export const opcoes = (nomes: Record<string, string>) =>
  Object.entries(nomes).map(([valor, rotulo]) => ({ valor, rotulo }));
