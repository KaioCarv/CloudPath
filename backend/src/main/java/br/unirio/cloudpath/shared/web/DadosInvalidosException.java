package br.unirio.cloudpath.shared.web;

import br.unirio.cloudpath.shared.web.Problemas.CampoInvalido;

/** Regra de validação que depende de estado e, por isso, não cabe em anotação no DTO. */
public class DadosInvalidosException extends ApiException {

    private final transient CampoInvalido campo;

    public DadosInvalidosException(String campo, String mensagem) {
        super(CodigoErro.DADOS_INVALIDOS);
        this.campo = new CampoInvalido(campo, mensagem);
    }

    CampoInvalido campo() {
        return campo;
    }
}
