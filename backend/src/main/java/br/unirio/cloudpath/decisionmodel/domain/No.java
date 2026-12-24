package br.unirio.cloudpath.decisionmodel.domain;

/** Nó do grafo: um critério a responder ou a estratégia em que a execução termina. */
public sealed interface No {

    String codigo();

    record Criterio(String codigo, String dimensao, String pergunta) implements No {}

    record Folha(Estrategia estrategia) implements No {

        @Override
        public String codigo() {
            return estrategia.name();
        }
    }
}
