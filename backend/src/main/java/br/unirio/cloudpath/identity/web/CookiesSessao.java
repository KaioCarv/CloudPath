package br.unirio.cloudpath.identity.web;

import br.unirio.cloudpath.identity.application.AutenticacaoService.Tokens;
import br.unirio.cloudpath.identity.domain.TokenOpaco;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.web.util.WebUtils;

/** Com o prefixo __Secure-, o navegador recusa um cookie destes gravado sem Secure ou por HTTP (ASVS 3.3.1). */
final class CookiesSessao {

    static final String ACESSO = "__Secure-cp_acesso";
    static final String RENOVACAO = "__Secure-cp_renovacao";
    private static final String CAMINHO_ACESSO = "/api";
    private static final String CAMINHO_RENOVACAO = "/api/auth";

    private CookiesSessao() {}

    static Optional<TokenOpaco> ler(HttpServletRequest req, String nome) {
        return Optional.ofNullable(WebUtils.getCookie(req, nome))
                .map(c -> c.getValue())
                .filter(v -> !v.isBlank())
                .map(TokenOpaco::new);
    }

    static void gravar(HttpServletResponse resp, Tokens tokens) {
        adicionar(resp, ACESSO, tokens.acesso().valor(), CAMINHO_ACESSO, tokens.validadeAcesso());
        adicionar(resp, RENOVACAO, tokens.renovacao().valor(), CAMINHO_RENOVACAO, tokens.validadeRenovacao());
    }

    static void apagar(HttpServletResponse resp) {
        adicionar(resp, ACESSO, "", CAMINHO_ACESSO, Duration.ZERO);
        adicionar(resp, RENOVACAO, "", CAMINHO_RENOVACAO, Duration.ZERO);
    }

    private static void adicionar(HttpServletResponse resp, String nome, String valor, String caminho, Duration validade) {
        resp.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(nome, valor)
                .httpOnly(true)
                .secure(true)
                .sameSite("Strict")
                .path(caminho)
                .maxAge(validade)
                .build()
                .toString());
    }
}
