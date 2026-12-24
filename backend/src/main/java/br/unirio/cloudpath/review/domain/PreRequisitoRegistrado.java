package br.unirio.cloudpath.review.domain;

import java.time.Instant;

/** @param evidencia opcional */
public record PreRequisitoRegistrado(
        TipoPreRequisito tipo, String descricao, String evidencia, Responsavel responsavel, Instant registradoEm) {}
