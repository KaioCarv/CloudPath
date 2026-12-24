package br.unirio.cloudpath.identity.web;

import br.unirio.cloudpath.identity.application.AutenticacaoService;
import br.unirio.cloudpath.identity.domain.TokenOpaco;
import br.unirio.cloudpath.shared.seguranca.Perfil;
import br.unirio.cloudpath.shared.seguranca.UsuarioAutenticado;
import br.unirio.cloudpath.shared.web.ApiException;
import br.unirio.cloudpath.shared.web.CodigoErro;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Autenticação")
class AutenticacaoController {

    record LoginRequisicao(
            @NotBlank @Email @Size(max = 254) String email, @NotBlank @Size(max = 128) String senha) {

        @Override
        public String toString() {
            return "LoginRequisicao[oculto]";
        }
    }

    record OrganizacaoResposta(UUID id, String nome) {}

    record UsuarioAtualResposta(
            UUID id, String nome, String email, List<Perfil> perfis, OrganizacaoResposta organizacao) {}

    private final AutenticacaoService autenticacao;

    AutenticacaoController(AutenticacaoService autenticacao) {
        this.autenticacao = autenticacao;
    }

    @GetMapping("/csrf")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Emite o cookie __Host-XSRF-TOKEN, exigido no cabeçalho X-XSRF-TOKEN em toda escrita")
    void csrf(@io.swagger.v3.oas.annotations.Parameter(hidden = true) CsrfToken token) {
        token.getToken();
    }

    @PostMapping("/login")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Inicia a sessão e grava os cookies. 401 para credenciais inválidas; 429 após excesso de falhas")
    void login(@Valid @RequestBody LoginRequisicao dados, HttpServletRequest req, HttpServletResponse resp) {
        var tokens = autenticacao.entrar(dados.email(), dados.senha(), req.getRemoteAddr());
        // Os cookies novos substituem os atuais: a sessão deles não pode continuar válida (ASVS 7.2.4).
        tokenAtual(req).ifPresent(autenticacao::sair);
        CookiesSessao.gravar(resp, tokens);
    }

    @PostMapping("/refresh")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Renova a sessão com rotação do token. Reuso encerra a sessão")
    void renovar(HttpServletRequest req, HttpServletResponse resp) {
        // A recusa não apaga cookies: poderia remover os de um login concluído nesse intervalo.
        var tokens = CookiesSessao.ler(req, CookiesSessao.RENOVACAO)
                .flatMap(autenticacao::renovar)
                .orElseThrow(() -> new ApiException(CodigoErro.NAO_AUTENTICADO));
        CookiesSessao.gravar(resp, tokens);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Revoga a sessão e apaga os cookies")
    void sair(HttpServletRequest req, HttpServletResponse resp) {
        tokenAtual(req).ifPresent(autenticacao::sair);
        CookiesSessao.apagar(resp);
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Usuário da sessão atual")
    UsuarioAtualResposta atual(@AuthenticationPrincipal UsuarioAutenticado u) {
        return new UsuarioAtualResposta(
                u.id(), u.nome(), u.email(), u.perfis().stream().sorted().toList(),
                new OrganizacaoResposta(u.organizacaoId(), u.organizacaoNome()));
    }

    private static Optional<TokenOpaco> tokenAtual(HttpServletRequest req) {
        return CookiesSessao.ler(req, CookiesSessao.RENOVACAO).or(() -> CookiesSessao.ler(req, CookiesSessao.ACESSO));
    }
}
