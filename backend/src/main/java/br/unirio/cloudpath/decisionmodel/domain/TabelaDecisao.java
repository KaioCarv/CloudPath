package br.unirio.cloudpath.decisionmodel.domain;

import br.unirio.cloudpath.decisionmodel.domain.No.Criterio;
import br.unirio.cloudpath.decisionmodel.domain.No.Folha;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Árvore na forma da tabela do PDF (seção 7): um critério por linha, com o destino de cada resposta. O destino é o
 * código de outro critério ou o nome de uma estratégia; nulo indica que ainda não foi definido.
 */
public record TabelaDecisao(String inicial, List<LinhaCriterio> criterios) {

    public record LinhaCriterio(String codigo, String dimensao, String pergunta, String sim, String nao) {}

    public TabelaDecisao {
        criterios = List.copyOf(criterios);
    }

    /** Linhas na ordem de leitura da árvore, a partir do inicial; as não alcançadas ficam no fim. */
    public static TabelaDecisao de(GrafoDecisao grafo) {
        Map<String, Criterio> criterios = new LinkedHashMap<>();
        grafo.nos().forEach(no -> {
            if (no instanceof Criterio c) {
                criterios.put(c.codigo(), c);
            }
        });
        Map<String, String> destinos = new HashMap<>();
        grafo.transicoes().forEach(t -> destinos.put(t.origem() + t.resposta(), t.destino()));
        var ordem = new LinkedHashSet<String>();
        ordenar(grafo.inicial(), criterios.keySet(), destinos, ordem);
        ordem.addAll(criterios.keySet());
        return new TabelaDecisao(grafo.inicial(), ordem.stream().map(criterios::get)
                .map(c -> new LinhaCriterio(c.codigo(), c.dimensao(), c.pergunta(),
                        destinos.get(c.codigo() + Resposta.SIM), destinos.get(c.codigo() + Resposta.NAO)))
                .toList());
    }

    private static void ordenar(String codigo, Set<String> criterios, Map<String, String> destinos, Set<String> ordem) {
        if (codigo == null || !criterios.contains(codigo) || !ordem.add(codigo)) {
            return;
        }
        ordenar(destinos.get(codigo + Resposta.SIM), criterios, destinos, ordem);
        ordenar(destinos.get(codigo + Resposta.NAO), criterios, destinos, ordem);
    }

    /** As folhas são as estratégias usadas como destino. */
    public GrafoDecisao paraGrafo() {
        var nos = new ArrayList<No>();
        criterios.forEach(c -> nos.add(new Criterio(c.codigo(), c.dimensao(), c.pergunta())));
        criterios.stream().flatMap(c -> Stream.of(c.sim(), c.nao()))
                .map(Estrategia::deCodigo).flatMap(Optional::stream).distinct().sorted()
                .forEach(e -> nos.add(new Folha(e)));
        var transicoes = new ArrayList<Transicao>();
        criterios.forEach(c -> {
            if (c.sim() != null) {
                transicoes.add(new Transicao(c.codigo(), Resposta.SIM, c.sim()));
            }
            if (c.nao() != null) {
                transicoes.add(new Transicao(c.codigo(), Resposta.NAO, c.nao()));
            }
        });
        return new GrafoDecisao(inicial, nos, transicoes);
    }
}
