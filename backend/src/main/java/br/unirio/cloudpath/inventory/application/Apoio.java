package br.unirio.cloudpath.inventory.application;

import br.unirio.cloudpath.shared.web.ApiException;
import br.unirio.cloudpath.shared.web.CodigoErro;

/** Regras comuns aos casos de uso do inventário. */
final class Apoio {

    /** Os itens de um sistema são auditados no próprio sistema, que nunca é apagado. */
    static final String RECURSO = "SISTEMA";

    private Apoio() {}

    static void conferirVersao(Long atual, long informada) {
        if (atual != informada) {
            throw new ApiException(CodigoErro.CONFLITO_DE_VERSAO);
        }
    }

    /** Texto em branco equivale a não informado. */
    static String opcional(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }

    /** Em alteração parcial, nulo mantém o valor e texto em branco o apaga. */
    static String opcional(String texto, String atual) {
        return texto == null ? atual : opcional(texto);
    }

    static <T> T ou(T informado, T atual) {
        return informado == null ? atual : informado;
    }
}
