package br.unirio.cloudpath.decisionmodel.domain;

import br.unirio.cloudpath.decisionmodel.domain.No.Criterio;
import br.unirio.cloudpath.decisionmodel.domain.No.Folha;
import br.unirio.cloudpath.decisionmodel.domain.Problema.Tipo;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Regras de publicação (RF14, T12; PDF, seção 7). Aponta todos os problemas de uma vez. Um nó com várias
 * entradas é válido: a árvore do artigo é um grafo acíclico.
 */
public final class ValidadorGrafo {

    private static final Map<Resposta, String> SAIDAS = Map.of(Resposta.SIM, "Sim", Resposta.NAO, "Não");

    private final GrafoDecisao grafo;
    private final Map<String, No> nos = new LinkedHashMap<>();
    private final Map<String, List<String>> destinos = new HashMap<>();
    private final List<Problema> problemas = new ArrayList<>();

    private ValidadorGrafo(GrafoDecisao grafo) {
        this.grafo = grafo;
    }

    public static List<Problema> validar(GrafoDecisao grafo) {
        return new ValidadorGrafo(grafo).validar();
    }

    private List<Problema> validar() {
        for (No no : grafo.nos()) {
            if (nos.putIfAbsent(no.codigo(), no) != null) {
                apontar(Tipo.CODIGO_REPETIDO, no.codigo(), "%s aparece mais de uma vez.".formatted(no.codigo()));
            }
        }
        boolean temInicial = nos.get(grafo.inicial()) instanceof Criterio;
        if (!temInicial) {
            apontar(Tipo.INICIAL_INVALIDO, null, "Defina como inicial um critério deste modelo.");
        }
        validarTransicoes();
        validarCiclos();
        if (temInicial) {
            validarAlcance();
        }
        return List.copyOf(problemas);
    }

    private void validarTransicoes() {
        var saidas = new HashSet<String>();
        for (Transicao t : grafo.transicoes()) {
            if (!(nos.get(t.origem()) instanceof Criterio) || !SAIDAS.containsKey(t.resposta())) {
                String motivo = nos.get(t.origem()) instanceof Folha
                        ? "%s é uma estratégia e não pode ter saída."
                        : "%s tem uma saída que não pertence ao modelo.";
                apontar(Tipo.TRANSICAO_INVALIDA, t.origem(), motivo.formatted(t.origem()));
                continue;
            }
            String saida = SAIDAS.get(t.resposta());
            if (!saidas.add(t.origem() + t.resposta())) {
                apontar(Tipo.TRANSICAO_REPETIDA, t.origem(),
                        "%s tem mais de um destino para %s.".formatted(t.origem(), saida));
            }
            if (nos.containsKey(t.destino())) {
                destinos.computeIfAbsent(t.origem(), o -> new ArrayList<>()).add(t.destino());
            } else {
                apontar(Tipo.DESTINO_INVALIDO, t.origem(),
                        "Em %s, o destino de %s não existe neste modelo.".formatted(t.origem(), saida));
            }
        }
        for (No no : nos.values()) {
            if (no instanceof Criterio) {
                for (Resposta r : List.of(Resposta.SIM, Resposta.NAO)) {
                    if (!saidas.contains(no.codigo() + r)) {
                        apontar(Tipo.TRANSICAO_AUSENTE, no.codigo(),
                                "%s não tem destino para %s.".formatted(no.codigo(), SAIDAS.get(r)));
                    }
                }
            }
        }
    }

    /** Busca em profundidade: voltar a um nó do caminho em curso fecha um ciclo. */
    private void validarCiclos() {
        var concluidos = new HashSet<String>();
        for (String codigo : nos.keySet()) {
            percorrer(codigo, new ArrayList<>(), concluidos);
        }
    }

    private void percorrer(String codigo, List<String> caminho, Set<String> concluidos) {
        int inicio = caminho.indexOf(codigo);
        if (inicio >= 0) {
            var ciclo = new ArrayList<>(caminho.subList(inicio, caminho.size()));
            ciclo.add(codigo);
            apontar(Tipo.CICLO, codigo, "O caminho %s volta ao ponto de partida.".formatted(String.join(" → ", ciclo)));
            return;
        }
        if (concluidos.contains(codigo)) {
            return;
        }
        caminho.add(codigo);
        destinos.getOrDefault(codigo, List.of()).forEach(d -> percorrer(d, caminho, concluidos));
        caminho.removeLast();
        concluidos.add(codigo);
    }

    private void validarAlcance() {
        var alcancados = new HashSet<String>();
        var fila = new ArrayDeque<>(List.of(grafo.inicial()));
        while (!fila.isEmpty()) {
            String codigo = fila.remove();
            if (alcancados.add(codigo)) {
                fila.addAll(destinos.getOrDefault(codigo, List.of()));
            }
        }
        for (String codigo : nos.keySet()) {
            if (!alcancados.contains(codigo)) {
                apontar(Tipo.NO_INALCANCAVEL, codigo,
                        "%s não é alcançado a partir de %s.".formatted(codigo, grafo.inicial()));
            }
        }
    }

    private void apontar(Tipo tipo, String no, String mensagem) {
        problemas.add(new Problema(tipo, no, mensagem));
    }
}
