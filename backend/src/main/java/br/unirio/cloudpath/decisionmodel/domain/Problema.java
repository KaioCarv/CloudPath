package br.unirio.cloudpath.decisionmodel.domain;

/** Motivo que impede a publicação. {@code no} é o código do nó envolvido, quando há um. */
public record Problema(Tipo tipo, String no, String mensagem) {

    public enum Tipo {
        INICIAL_INVALIDO,
        CODIGO_REPETIDO,
        TRANSICAO_AUSENTE,
        TRANSICAO_REPETIDA,
        TRANSICAO_INVALIDA,
        DESTINO_INVALIDO,
        CICLO,
        NO_INALCANCAVEL
    }
}
