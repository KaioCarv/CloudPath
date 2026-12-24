package br.unirio.cloudpath.assessment.domain;

import br.unirio.cloudpath.decisionmodel.domain.Resposta;
import java.time.Instant;

/**
 * Resposta gravada a um critério, com a evidência informada (RF08).
 *
 * @param invalidada resposta anterior do caminho mudou depois desta (RN03): o texto permanece, sem valer no motor
 */
public record RespostaRegistrada(
        String criterio, Resposta valor, String justificativa, String evidencia, Instant respondidaEm,
        boolean invalidada) {}
