package br.unirio.cloudpath.assessment.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * Aplicação de uma versão do modelo a um sistema (RF06), sem as respostas.
 *
 * @param sistema nome atual no inventário, mesmo que o sistema tenha sido excluído
 */
public record Avaliacao(
        UUID id, SistemaAvaliado sistema, UUID modeloId, String modeloIdentificador, AutorAvaliacao autor,
        StatusAvaliacao status, Instant criadaEm, Instant atualizadaEm, Instant concluidaEm, long versao) {

    public record SistemaAvaliado(UUID id, String nome, boolean excluido) {}

    public record AutorAvaliacao(UUID id, String nome) {}

    public boolean concluida() {
        return status == StatusAvaliacao.CONCLUIDA;
    }
}
