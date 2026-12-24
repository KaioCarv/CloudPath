package br.unirio.cloudpath.shared.web;

import java.util.Map;

/** Falha prevista, convertida em problem+json. */
public class ApiException extends RuntimeException {

    private final CodigoErro codigo;

    public ApiException(CodigoErro codigo) {
        super(codigo.mensagem());
        this.codigo = codigo;
    }

    public CodigoErro codigo() {
        return codigo;
    }

    /** Propriedades acrescentadas ao corpo da resposta. Não incluir dado que o chamador não possa consultar. */
    public Map<String, Object> detalhes() {
        return Map.of();
    }
}
