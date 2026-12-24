package br.unirio.cloudpath.decisionmodel.domain;

import br.unirio.cloudpath.decisionmodel.domain.No.Criterio;
import java.util.Map;
import java.util.UUID;

/** Versão publicada, pronta para execução, com o texto de cada critério por código. */
public record ModeloExecutavel(UUID id, String identificador, MotorDecisao motor, Map<String, Criterio> criterios) {

    public ModeloExecutavel {
        criterios = Map.copyOf(criterios);
    }
}
