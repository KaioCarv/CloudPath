package br.unirio.cloudpath.decisionmodel.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * Versão do modelo de decisão, sem o conteúdo da árvore.
 *
 * @param global verdadeiro para o modelo comum a todas as organizações, que é somente leitura (ADR 0006)
 * @param base   versão publicada que deu origem a esta; nula no modelo original
 */
public record Modelo(
        UUID id, String identificador, String descricao, boolean global, ModeloBase base, StatusModelo status,
        Instant publicadoEm, Instant criadoEm, Instant atualizadoEm, long versao) {

    public record ModeloBase(UUID id, String identificador) {}

    public boolean publicado() {
        return status == StatusModelo.PUBLICADO;
    }
}
