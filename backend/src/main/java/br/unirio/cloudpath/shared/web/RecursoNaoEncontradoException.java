package br.unirio.cloudpath.shared.web;

/** Recurso inexistente ou de outra organização; a resposta não distingue os casos. */
public class RecursoNaoEncontradoException extends ApiException {

    public RecursoNaoEncontradoException() {
        super(CodigoErro.NAO_ENCONTRADO);
    }
}
