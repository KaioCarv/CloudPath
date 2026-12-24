package br.unirio.cloudpath.decisionmodel.domain;

import java.util.List;

/**
 * Resultado da execução. Ou há estratégia, ou há um próximo critério a responder, nunca ambos.
 *
 * @param caminho critérios percorridos com SIM ou NAO, na ordem
 * @param proximo critério sem resposta, ou respondido como DESCONHECIDO, em que a execução parou
 */
public record Resultado(Estrategia estrategia, List<Passo> caminho, String proximo) {

    public enum Status {
        CONCLUIDA,
        PENDENTE
    }

    public record Passo(String criterio, Resposta resposta) {}

    public Resultado {
        caminho = List.copyOf(caminho);
        if ((estrategia == null) == (proximo == null)) {
            throw new IllegalArgumentException("Resultado exige estratégia ou próximo critério, e não ambos");
        }
    }

    public Status status() {
        return estrategia == null ? Status.PENDENTE : Status.CONCLUIDA;
    }
}
