package br.unirio.cloudpath.decisionmodel.domain;

import br.unirio.cloudpath.decisionmodel.domain.No.Folha;
import br.unirio.cloudpath.decisionmodel.domain.Resultado.Passo;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Motor determinístico (RF09; PDF, seção 7). Segue as transições do modelo a partir do nó inicial. Não conhece
 * nenhum critério em particular: a árvore é dado.
 */
public final class MotorDecisao {

    private final String inicial;
    private final Map<String, No> nos;
    private final Map<String, Map<Resposta, String>> destinos = new HashMap<>();

    /** Recusa modelo inválido: o motor nunca o executa. */
    public MotorDecisao(GrafoDecisao grafo) {
        List<Problema> problemas = ValidadorGrafo.validar(grafo);
        if (!problemas.isEmpty()) {
            throw new IllegalArgumentException("Modelo inválido: " + problemas);
        }
        this.inicial = grafo.inicial();
        this.nos = grafo.nos().stream().collect(Collectors.toUnmodifiableMap(No::codigo, no -> no));
        grafo.transicoes().forEach(t -> destinos
                .computeIfAbsent(t.origem(), o -> new EnumMap<>(Resposta.class))
                .put(t.resposta(), t.destino()));
    }

    /** Lê apenas as respostas do caminho; as demais não influenciam o resultado (RN03). */
    public Resultado executar(Map<String, Resposta> respostas) {
        var caminho = new ArrayList<Passo>();
        String atual = inicial;
        while (!(nos.get(atual) instanceof Folha folha)) {
            Resposta resposta = respostas.getOrDefault(atual, Resposta.DESCONHECIDO);
            if (resposta == Resposta.DESCONHECIDO) {
                return new Resultado(null, caminho, atual);
            }
            caminho.add(new Passo(atual, resposta));
            atual = destinos.get(atual).get(resposta);
        }
        return new Resultado(folha.estrategia(), caminho, null);
    }
}
