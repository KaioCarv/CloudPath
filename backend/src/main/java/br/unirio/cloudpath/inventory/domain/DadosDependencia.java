package br.unirio.cloudpath.inventory.domain;

/** O destino é um sistema do inventário ou um nome externo, nunca ambos. */
public record DadosDependencia(
        Sistema destino, String nomeExterno, String tipo, Criticidade criticidade, String descricao) {

    public DadosDependencia {
        if ((destino == null) == (nomeExterno == null)) {
            throw new IllegalArgumentException("A dependência exige exatamente um destino");
        }
    }
}
