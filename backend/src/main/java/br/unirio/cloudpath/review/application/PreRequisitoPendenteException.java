package br.unirio.cloudpath.review.application;

import br.unirio.cloudpath.review.domain.TipoPreRequisito;
import br.unirio.cloudpath.shared.web.ApiException;
import br.unirio.cloudpath.shared.web.CodigoErro;
import java.util.List;
import java.util.Map;

/** Aprovação recusada, com o que falta registrar (RN06, RN07). */
class PreRequisitoPendenteException extends ApiException {

    private final transient List<TipoPreRequisito> pendencias;

    PreRequisitoPendenteException(List<TipoPreRequisito> pendencias) {
        super(CodigoErro.PRE_REQUISITO_PENDENTE);
        this.pendencias = pendencias;
    }

    @Override
    public Map<String, Object> detalhes() {
        return Map.of("pendencias", pendencias);
    }
}
