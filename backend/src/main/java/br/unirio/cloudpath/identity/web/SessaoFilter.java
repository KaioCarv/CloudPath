package br.unirio.cloudpath.identity.web;

import br.unirio.cloudpath.identity.application.AutenticacaoService;
import br.unirio.cloudpath.shared.seguranca.UsuarioAutenticado;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/** Converte o cookie de acesso em identidade. Token inválido segue como anônimo. */
class SessaoFilter extends OncePerRequestFilter {

    private final AutenticacaoService autenticacao;

    SessaoFilter(AutenticacaoService autenticacao) {
        this.autenticacao = autenticacao;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse resp, FilterChain cadeia)
            throws ServletException, IOException {
        CookiesSessao.ler(req, CookiesSessao.ACESSO)
                .flatMap(autenticacao::autenticar)
                .ifPresent(SessaoFilter::definirIdentidade);
        cadeia.doFilter(req, resp);
    }

    private static void definirIdentidade(UsuarioAutenticado usuario) {
        var autoridades = usuario.perfis().stream()
                .map(p -> new SimpleGrantedAuthority("ROLE_" + p.name()))
                .toList();
        var contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(usuario, null, autoridades));
        SecurityContextHolder.setContext(contexto);
    }
}
