package br.unirio.cloudpath.inventory.web;

import br.unirio.cloudpath.inventory.application.DependenciaService;
import br.unirio.cloudpath.inventory.application.DependenciaService.DependenciaResumo;
import br.unirio.cloudpath.inventory.application.DependenciaService.Pedido;
import br.unirio.cloudpath.inventory.application.DependenciaService.Sentido;
import br.unirio.cloudpath.inventory.domain.Criticidade;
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
@RequestMapping("/api/sistemas/{id}/dependencias")
@Tag(name = "Inventário")
class DependenciaController {

    record NovaDependenciaRequisicao(
            UUID destinoId,
            @Size(max = 160) @Pattern(regexp = Texto.UMA_LINHA, message = Texto.MENSAGEM_UMA_LINHA)
                    String nomeExterno,
            @NotNull @Size(max = 80) @Pattern(regexp = Texto.OBRIGATORIO, message = Texto.MENSAGEM_OBRIGATORIO)
                    String tipo,
            @NotNull Criticidade criticidade,
            @NotNull @Size(max = 1000) @Pattern(regexp = Texto.OBRIGATORIO_VARIAS_LINHAS,
                    message = Texto.MENSAGEM_OBRIGATORIO_VARIAS_LINHAS) String descricao) {}

    record AlteracaoDependenciaRequisicao(
            @NotNull Long versao,
            UUID destinoId,
            @Size(max = 160) @Pattern(regexp = Texto.UMA_LINHA, message = Texto.MENSAGEM_UMA_LINHA)
                    String nomeExterno,
            @Size(max = 80) @Pattern(regexp = Texto.OBRIGATORIO, message = Texto.MENSAGEM_OBRIGATORIO) String tipo,
            Criticidade criticidade,
            @Size(max = 1000) @Pattern(regexp = Texto.OBRIGATORIO_VARIAS_LINHAS,
                    message = Texto.MENSAGEM_OBRIGATORIO_VARIAS_LINHAS) String descricao) {}

    private final DependenciaService dependencias;

    DependenciaController(DependenciaService dependencias) {
        this.dependencias = dependencias;
    }

    @GetMapping
    @PreAuthorize(SistemaController.LEITURA)
    @Operation(summary = "Lista as dependências do sistema, na ordem de cadastro. SAIDA: o que ele usa. "
            + "ENTRADA: quais sistemas o usam")
    PaginaResposta<DependenciaResumo> listar(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "SAIDA") Sentido sentido,
            @RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PaginaResposta.de(dependencias.listar(id, sentido, page, size));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(SistemaController.ESCRITA)
    @Operation(summary = "Registra uma dependência. Exige destinoId ou nomeExterno, e não ambos. "
            + "404 se o destino não existir na organização")
    DependenciaResumo adicionar(
            @PathVariable UUID id,
            @Valid @RequestBody NovaDependenciaRequisicao d,
            @AuthenticationPrincipal UsuarioAutenticado ator) {
        return dependencias.adicionar(
                id, new Pedido(d.destinoId(), d.nomeExterno(), d.tipo(), d.criticidade(), d.descricao()), ator);
    }

    @PatchMapping("/{dependenciaId}")
    @PreAuthorize(SistemaController.ESCRITA)
    @Operation(summary = "Altera os campos informados. Destino interno e nome externo substituem um ao outro. "
            + "409 em conflito de versão")
    DependenciaResumo alterar(
            @PathVariable UUID id,
            @PathVariable UUID dependenciaId,
            @Valid @RequestBody AlteracaoDependenciaRequisicao d,
            @AuthenticationPrincipal UsuarioAutenticado ator) {
        return dependencias.alterar(
                id, dependenciaId, d.versao(),
                new Pedido(d.destinoId(), d.nomeExterno(), d.tipo(), d.criticidade(), d.descricao()), ator);
    }

    @DeleteMapping("/{dependenciaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(SistemaController.ESCRITA)
    @Operation(summary = "Remove a dependência. 409 em conflito de versão")
    void remover(
            @PathVariable UUID id,
            @PathVariable UUID dependenciaId,
            @RequestParam long versao,
            @AuthenticationPrincipal UsuarioAutenticado ator) {
        dependencias.remover(id, dependenciaId, versao, ator);
    }
}
