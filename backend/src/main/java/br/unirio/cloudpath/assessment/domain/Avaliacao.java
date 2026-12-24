package br.unirio.cloudpath.assessment.domain;

import br.unirio.cloudpath.inventory.domain.SituacaoAvaliacao;
import java.time.Instant;
import java.util.UUID;

/**
 * Aplicação de uma versão do modelo a um sistema (RF06), sem as respostas.
 *
 * @param sistema   nome atual no inventário, mesmo que o sistema tenha sido excluído
 * @param situacao  derivada no banco, com a revisão do gestor (D5)
 * @param restricao nula em rascunho e no que foi concluído antes de a declaração existir
 */
public record Avaliacao(
        UUID id, SistemaAvaliado sistema, UUID modeloId, String modeloIdentificador, AutorAvaliacao autor,
        StatusAvaliacao status, SituacaoAvaliacao situacao, Instant criadaEm, Instant atualizadaEm,
        Instant concluidaEm, RestricaoDeclarada restricao, long versao) {

    public record SistemaAvaliado(UUID id, String nome, boolean excluido) {}

    public record AutorAvaliacao(UUID id, String nome) {}

    public boolean concluida() {
        return status == StatusAvaliacao.CONCLUIDA;
    }
}
