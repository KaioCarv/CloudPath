package br.unirio.cloudpath.inventory.web;

import br.unirio.cloudpath.inventory.application.TecnologiaService;
import br.unirio.cloudpath.inventory.application.TecnologiaService.TecnologiaResumo;
import br.unirio.cloudpath.inventory.domain.DadosTecnologia;
import br.unirio.cloudpath.shared.seguranca.UsuarioAutenticado;
import br.unirio.cloudpath.shared.web.PaginaResposta;
import br.unirio.cloudpath.shared.web.Texto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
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
@RequestMapping("/api/sistemas/{id}/tecnologias")
@Tag(name = "Inventário")
class TecnologiaController {

    record NovaTecnologiaRequisicao(
            @NotNull @Size(max = 80) @Pattern(regexp = Texto.OBRIGATORIO, message = Texto.MENSAGEM_OBRIGATORIO)
                    String tipo,
            @NotNull @Size(max = 160) @Pattern(regexp = Texto.OBRIGATORIO, message = Texto.MENSAGEM_OBRIGATORIO)
                    String nome,
            @Size(max = 60) @Pattern(regexp = Texto.UMA_LINHA, message = Texto.MENSAGEM_UMA_LINHA)
                    String versaoTecnologia,
            @Size(max = 1000) @Pattern(regexp = Texto.VARIAS_LINHAS, message = Texto.MENSAGEM_VARIAS_LINHAS)
                    String evidencia) {}

    record AlteracaoTecnologiaRequisicao(
            @NotNull Long versao,
            @Size(max = 80) @Pattern(regexp = Texto.OBRIGATORIO, message = Texto.MENSAGEM_OBRIGATORIO) String tipo,
            @Size(max = 160) @Pattern(regexp = Texto.OBRIGATORIO, message = Texto.MENSAGEM_OBRIGATORIO) String nome,
            @Size(max = 60) @Pattern(regexp = Texto.UMA_LINHA, message = Texto.MENSAGEM_UMA_LINHA)
                    String versaoTecnologia,
            @Size(max = 1000) @Pattern(regexp = Texto.VARIAS_LINHAS, message = Texto.MENSAGEM_VARIAS_LINHAS)
                    String evidencia) {}

    private final TecnologiaService tecnologias;

    TecnologiaController(TecnologiaService tecnologias) {
        this.tecnologias = tecnologias;
    }

    @GetMapping
    @PreAuthorize(SistemaController.LEITURA)
    @Operation(summary = "Lista as tecnologias do sistema, por tipo e nome")
    PaginaResposta<TecnologiaResumo> listar(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PaginaResposta.de(tecnologias.listar(id, page, size));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(SistemaController.ESCRITA)
    @Operation(summary = "Registra uma tecnologia do sistema")
    TecnologiaResumo adicionar(
            @PathVariable UUID id,
            @Valid @RequestBody NovaTecnologiaRequisicao d,
            @AuthenticationPrincipal UsuarioAutenticado ator) {
        return tecnologias.adicionar(
                id, new DadosTecnologia(d.tipo(), d.nome(), d.versaoTecnologia(), d.evidencia()), ator);
    }

    @PatchMapping("/{tecnologiaId}")
    @PreAuthorize(SistemaController.ESCRITA)
    @Operation(summary = "Altera os campos informados. Versão da tecnologia ou evidência em branco apaga o valor. "
            + "409 em conflito de versão do registro")
    TecnologiaResumo alterar(
            @PathVariable UUID id,
            @PathVariable UUID tecnologiaId,
            @Valid @RequestBody AlteracaoTecnologiaRequisicao d,
            @AuthenticationPrincipal UsuarioAutenticado ator) {
        return tecnologias.alterar(
                id, tecnologiaId, d.versao(),
                new DadosTecnologia(d.tipo(), d.nome(), d.versaoTecnologia(), d.evidencia()), ator);
    }

    @DeleteMapping("/{tecnologiaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(SistemaController.ESCRITA)
    @Operation(summary = "Remove a tecnologia do sistema. 409 em conflito de versão")
    void remover(
            @PathVariable UUID id,
            @PathVariable UUID tecnologiaId,
            @RequestParam long versao,
            @AuthenticationPrincipal UsuarioAutenticado ator) {
        tecnologias.remover(id, tecnologiaId, versao, ator);
    }
}
