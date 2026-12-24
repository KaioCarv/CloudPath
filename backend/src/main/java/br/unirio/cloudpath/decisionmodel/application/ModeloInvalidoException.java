package br.unirio.cloudpath.decisionmodel.application;

import br.unirio.cloudpath.decisionmodel.domain.Problema;
import br.unirio.cloudpath.shared.web.ApiException;
import br.unirio.cloudpath.shared.web.CodigoErro;
import java.util.List;
import java.util.Map;

/** Publicação recusada, com tudo o que precisa ser corrigido (T12). */
class ModeloInvalidoException extends ApiException {

    private final transient List<Problema> problemas;

    ModeloInvalidoException(List<Problema> problemas) {
        super(CodigoErro.MODELO_INVALIDO);
        this.problemas = problemas;
    }

    @Override
    public Map<String, Object> detalhes() {
        return Map.of("problemas", problemas);
    }
}
