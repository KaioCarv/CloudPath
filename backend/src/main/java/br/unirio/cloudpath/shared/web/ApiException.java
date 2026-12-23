package br.unirio.cloudpath.shared.web;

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
}
