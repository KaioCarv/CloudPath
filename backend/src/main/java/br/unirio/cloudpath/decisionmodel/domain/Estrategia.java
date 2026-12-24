package br.unirio.cloudpath.decisionmodel.domain;

import java.util.Arrays;
import java.util.Optional;

/** Taxonomia de sete estratégias do artigo de origem (PDF, seção 8). */
public enum Estrategia {
    REHOST,
    REPLATFORM,
    REFACTOR,
    REARCHITECT,
    REPURCHASE,
    RETAIN,
    RETIRE;

    public static Optional<Estrategia> deCodigo(String codigo) {
        return Arrays.stream(values()).filter(e -> e.name().equals(codigo)).findFirst();
    }
}
