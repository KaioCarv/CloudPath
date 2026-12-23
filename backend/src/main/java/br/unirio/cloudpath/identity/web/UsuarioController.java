package br.unirio.cloudpath.identity.web;

import br.unirio.cloudpath.identity.application.UsuarioService;
import br.unirio.cloudpath.identity.application.UsuarioService.Alteracao;
import br.unirio.cloudpath.identity.application.UsuarioService.UsuarioCriado;
import br.unirio.cloudpath.identity.application.UsuarioService.UsuarioResumo;
import br.unirio.cloudpath.shared.seguranca.Perfil;
import br.unirio.cloudpath.shared.seguranca.UsuarioAutenticado;
import br.unirio.cloudpath.shared.web.PaginaResposta;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/usuarios")
@PreAuthorize("hasRole('ADMINISTRADOR')")
@Tag(name = "Usuários")
class UsuarioController {

    /** Ao menos um caractere visível e nenhum de controle, como quebra de linha. */
    private static final String TEXTO_DE_UMA_LINHA = "(?U)(?=.*\\S)\\P{Cntrl}*";

    private static final String MENSAGEM_NOME = "deve ter ao menos um caractere visível, em uma única linha";

    /** Somente ASCII sem espaços, para que a forma em minúsculas seja a mesma na aplicação e no banco. */
    private static final String ASCII_VISIVEL = "[\\x21-\\x7e]+";

    record NovoUsuarioRequisicao(
            @NotNull @Size(max = 160) @Pattern(regexp = TEXTO_DE_UMA_LINHA, message = MENSAGEM_NOME) String nome,
            @NotNull @Email(regexp = ASCII_VISIVEL) @Size(max = 254) String email,
            @NotEmpty Set<@NotNull Perfil> perfis) {}

    record AlteracaoRequisicao(
            @NotNull Long versao,
            @Size(max = 160) @Pattern(regexp = TEXTO_DE_UMA_LINHA, message = MENSAGEM_NOME) String nome,
            @Email(regexp = ASCII_VISIVEL) @Size(max = 254) String email,
            @Size(min = 1) Set<@NotNull Perfil> perfis,
            Boolean ativo) {}

    private final UsuarioService usuarios;

    UsuarioController(UsuarioService usuarios) {
        this.usuarios = usuarios;
    }

    @GetMapping
    @Operation(summary = "Lista os usuários da organização, em ordem de nome")
    PaginaResposta<UsuarioResumo> listar(
            @RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PaginaResposta.de(usuarios.listar(page, size));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulta um usuário da organização. 404 se não existir ou for de outra organização")
    UsuarioResumo buscar(@PathVariable UUID id) {
        return usuarios.buscar(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cria um usuário sem senha e envia o convite. 409 se o e-mail já estiver em uso")
    UsuarioCriado criar(
            @Valid @RequestBody NovoUsuarioRequisicao dados, @AuthenticationPrincipal UsuarioAutenticado ator) {
        return usuarios.criar(dados.nome(), dados.email(), dados.perfis(), ator);
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Altera os campos informados. Desativar encerra as sessões. 409 em conflito de versão, "
            + "e-mail em uso ou se a organização ficaria sem administrador")
    UsuarioResumo alterar(
            @PathVariable UUID id,
            @Valid @RequestBody AlteracaoRequisicao dados,
            @AuthenticationPrincipal UsuarioAutenticado ator) {
        return usuarios.alterar(
                id, new Alteracao(dados.versao(), dados.nome(), dados.email(), dados.perfis(), dados.ativo()), ator);
    }

    @PostMapping("/{id}/convite")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Envia novo convite e invalida o anterior. 409 se o usuário já tiver senha ou estiver desativado")
    void convidar(@PathVariable UUID id, @AuthenticationPrincipal UsuarioAutenticado ator) {
        usuarios.reenviarConvite(id, ator);
    }
}
