package br.unirio.cloudpath.assessment.application;

import br.unirio.cloudpath.shared.web.ApiException;
import br.unirio.cloudpath.shared.web.CodigoErro;
import java.util.Map;

/** Conclusão recusada, com o critério que falta responder (RN02). */
class AvaliacaoPendenteException extends ApiException {

    private final String proximo;

    AvaliacaoPendenteException(String proximo) {
        super(CodigoErro.AVALIACAO_PENDENTE);
        this.proximo = proximo;
    }

    @Override
    public Map<String, Object> detalhes() {
        return Map.of("proximo", proximo);
    }
}
