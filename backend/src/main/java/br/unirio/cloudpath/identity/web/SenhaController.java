package br.unirio.cloudpath.identity.web;

import br.unirio.cloudpath.identity.application.SenhaService;
import br.unirio.cloudpath.identity.domain.TokenOpaco;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth/senha")
@Tag(name = "Senha")
class SenhaController {

    record SolicitacaoRequisicao(@NotBlank @Email @Size(max = 254) String email) {

        @Override
        public String toString() {
            return "SolicitacaoRequisicao[oculto]";
        }
    }

    record RedefinicaoRequisicao(
            @NotBlank @Size(max = 128) String token, @NotNull @Size(min = 12, max = 128) String senha) {

        @Override
        public String toString() {
            return "RedefinicaoRequisicao[oculto]";
        }
    }

    private final SenhaService senhas;

    SenhaController(SenhaService senhas) {
        this.senhas = senhas;
    }

    @PostMapping("/solicitar")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Pede um link para redefinir a senha. A resposta é a mesma, exista ou não o e-mail")
    void solicitar(@Valid @RequestBody SolicitacaoRequisicao dados, HttpServletRequest req) {
        senhas.solicitar(dados.email(), req.getRemoteAddr());
    }

    @PostMapping("/redefinir")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Define a senha com o link de uso único e encerra as sessões abertas da pessoa")
    void redefinir(@Valid @RequestBody RedefinicaoRequisicao dados, HttpServletRequest req) {
        senhas.redefinir(new TokenOpaco(dados.token()), dados.senha(), req.getRemoteAddr());
    }
}
