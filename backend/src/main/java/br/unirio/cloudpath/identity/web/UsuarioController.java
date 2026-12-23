package br.unirio.cloudpath.identity.web;

import br.unirio.cloudpath.identity.application.UsuarioService;
import br.unirio.cloudpath.identity.application.UsuarioService.UsuarioResumo;
import br.unirio.cloudpath.shared.web.PaginaResposta;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/usuarios")
@PreAuthorize("hasRole('ADMINISTRADOR')")
@Tag(name = "Usuários")
class UsuarioController {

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
}
