package br.unirio.cloudpath.assessment.domain;

/**
 * Declaração feita na conclusão. Não altera o caminho nem a recomendação.
 *
 * @param descricao presente só quando há restrição conhecida
 */
public record RestricaoDeclarada(RestricaoConhecida conhecida, String descricao) {

    public RestricaoDeclarada {
        if ((conhecida == RestricaoConhecida.SIM) == (descricao == null)) {
            throw new IllegalArgumentException("Só restrição conhecida tem descrição, e ela é obrigatória");
        }
    }
}
