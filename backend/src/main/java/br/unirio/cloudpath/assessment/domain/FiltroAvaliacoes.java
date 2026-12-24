package br.unirio.cloudpath.assessment.domain;

import br.unirio.cloudpath.inventory.domain.SituacaoAvaliacao;
import java.util.UUID;

/** Critério nulo não restringe. */
public record FiltroAvaliacoes(UUID sistemaId, StatusAvaliacao status, SituacaoAvaliacao situacao) {}
