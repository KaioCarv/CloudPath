package br.unirio.cloudpath.decisionmodel.domain;

import java.util.List;

/** Conteúdo de um modelo como está gravado. Pode estar incompleto ou inválido enquanto é rascunho. */
public record GrafoDecisao(String inicial, List<No> nos, List<Transicao> transicoes) {

    public GrafoDecisao {
        nos = List.copyOf(nos);
        transicoes = List.copyOf(transicoes);
    }
}
