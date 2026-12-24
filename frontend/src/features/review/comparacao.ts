import type { Avaliacao } from '../assessment/api';
import { NOME_RESTRICAO, NOME_VALOR } from '../assessment/rotulos';
import { NOME_AMBIENTE, NOME_CRITICIDADE } from '../inventory/rotulos';
import type { Relatorio } from './api';
import { nomeEstrategia } from './Elementos';
import { NOME_APROVACAO } from './rotulos';

export type Linha = { item: string; detalhe?: string; a: string; b: string };

const restricao = ({ restricao: r }: Avaliacao) =>
  r ? [NOME_RESTRICAO[r.conhecida], r.descricao].filter(Boolean).join(': ') : 'Não declarada';

const aprovada = ({ avaliacao, aprovacao }: Relatorio) => {
  const [vigente] = aprovacao.revisoes;
  if (!vigente) return NOME_APROVACAO[aprovacao.situacao];
  return nomeEstrategia(vigente.estrategiaAlternativa ?? avaliacao.recomendacao?.estrategia ?? '');
};

const lista = (itens: string[]) => (itens.length === 0 ? 'Nenhuma' : itens.join('\n'));

/** Dados de cada avaliação que podem ter mudado entre uma e outra. */
const CAMPOS: [item: string, valor: (r: Relatorio) => string][] = [
  ['Recomendação do modelo', (r) => nomeEstrategia(r.avaliacao.recomendacao?.estrategia ?? '')],
  ['Estratégia aprovada pelo gestor', aprovada],
  ['Modelo de decisão', (r) => r.avaliacao.modelo.identificador],
  ['Restrição legal ou contratual', (r) => restricao(r.avaliacao)],
];

const ATIVO: [item: string, valor: (ativo: Avaliacao['ativo']) => string][] = [
  ['Nome do sistema', (s) => s.nome],
  ['Descrição', (s) => s.descricao],
  ['Arquitetura', (s) => s.arquitetura ?? 'Não informada'],
  ['Ambiente', (s) => NOME_AMBIENTE[s.ambiente]],
  ['Criticidade', (s) => NOME_CRITICIDADE[s.criticidade]],
  [
    'Tecnologias',
    (s) => lista(s.tecnologias.map((t) => [t.nome, t.versaoTecnologia].filter(Boolean).join(' '))),
  ],
  ['Depende de', (s) => lista(s.dependencias.map((d) => `${d.nome} (${d.tipo})`))],
  ['É necessário para', (s) => lista(s.dependentes.map((d) => `${d.nome} (${d.tipo})`))],
];

/** Critérios de `a`, na ordem do caminho, seguidos dos que só aparecem em `b`. */
function criterios(a: Relatorio, b: Relatorio): Linha[] {
  const [deA, deB] = [a, b].map(
    (r) => new Map(r.avaliacao.resultado.caminho.map((c) => [c.criterio, c])),
  ) as [Map<string, CriterioRespondido>, Map<string, CriterioRespondido>];
  return [...new Set([...deA.keys(), ...deB.keys()])].map((codigo) => {
    const [emA, emB] = [deA.get(codigo), deB.get(codigo)];
    const base = emA ?? emB;
    const mudou = emA && emB && emA.pergunta !== emB.pergunta;
    return {
      item: `${codigo} · ${base?.dimensao}`,
      detalhe: mudou
        ? 'A pergunta não é a mesma nas duas versões do modelo.'
        : (base?.pergunta ?? ''),
      a: emA ? NOME_VALOR[emA.resposta] : 'Fora do caminho',
      b: emB ? NOME_VALOR[emB.resposta] : 'Fora do caminho',
    };
  });
}
type CriterioRespondido = Avaliacao['resultado']['caminho'][number];

/** RF11: o que há em cada avaliação, lado a lado. Nenhuma estratégia é calculada aqui. */
export const comparar = (a: Relatorio, b: Relatorio) => ({
  resultado: CAMPOS.map(([item, valor]): Linha => ({ item, a: valor(a), b: valor(b) })),
  criterios: criterios(a, b),
  sistema: ATIVO.map(([item, valor]): Linha => ({
    item,
    a: valor(a.avaliacao.ativo),
    b: valor(b.avaliacao.ativo),
  })),
});
