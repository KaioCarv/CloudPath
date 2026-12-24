package br.unirio.cloudpath.inventory.web;

import br.unirio.cloudpath.inventory.application.SistemaService;
import br.unirio.cloudpath.inventory.application.SistemaService.SistemaDetalhe;
import br.unirio.cloudpath.inventory.application.SistemaService.SistemaResumo;
import br.unirio.cloudpath.inventory.domain.Ambiente;
import br.unirio.cloudpath.inventory.domain.Criticidade;
import br.unirio.cloudpath.inventory.domain.DadosSistema;
import br.unirio.cloudpath.inventory.domain.FiltroSistemas;
import br.unirio.cloudpath.inventory.domain.SituacaoAvaliacao;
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
@RequestMapping("/api/sistemas")
@Tag(name = "Inventário")
class SistemaController {

    static final String LEITURA = "hasAnyRole('ADMINISTRADOR', 'ANALISTA', 'GESTOR')";
    static final String ESCRITA = "hasRole('ANALISTA')";

    record NovoSistemaRequisicao(
            @NotNull @Size(max = 160) @Pattern(regexp = Texto.OBRIGATORIO, message = Texto.MENSAGEM_OBRIGATORIO)
                    String nome,
            @NotNull @Size(max = 2000) @Pattern(regexp = Texto.OBRIGATORIO_VARIAS_LINHAS,
                    message = Texto.MENSAGEM_OBRIGATORIO_VARIAS_LINHAS) String descricao,
            @Size(max = 500) @Pattern(regexp = Texto.VARIAS_LINHAS, message = Texto.MENSAGEM_VARIAS_LINHAS)
                    String arquitetura,
            @NotNull Ambiente ambiente,
            @NotNull Criticidade criticidade) {}

    record AlteracaoSistemaRequisicao(
            @NotNull Long versao,
            @Size(max = 160) @Pattern(regexp = Texto.OBRIGATORIO, message = Texto.MENSAGEM_OBRIGATORIO) String nome,
            @Size(max = 2000) @Pattern(regexp = Texto.OBRIGATORIO_VARIAS_LINHAS,
                    message = Texto.MENSAGEM_OBRIGATORIO_VARIAS_LINHAS) String descricao,
            @Size(max = 500) @Pattern(regexp = Texto.VARIAS_LINHAS, message = Texto.MENSAGEM_VARIAS_LINHAS)
                    String arquitetura,
            Ambiente ambiente,
            Criticidade criticidade) {}

    private final SistemaService sistemas;

    SistemaController(SistemaService sistemas) {
        this.sistemas = sistemas;
    }

    @GetMapping
    @PreAuthorize(LEITURA)
    @Operation(summary = "Lista os sistemas da organização, em ordem de nome. O filtro por nome busca qualquer trecho, "
            + "sem distinguir maiúsculas e acentos. A situação é a da avaliação mais recente")
    PaginaResposta<SistemaResumo> listar(
            @RequestParam(required = false) @Size(max = 160)
                    @Pattern(regexp = Texto.UMA_LINHA, message = Texto.MENSAGEM_UMA_LINHA) String nome,
            @RequestParam(required = false) Ambiente ambiente,
            @RequestParam(required = false) Criticidade criticidade,
            @RequestParam(required = false) SituacaoAvaliacao situacao,
            @RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PaginaResposta.de(
                sistemas.listar(new FiltroSistemas(nome, ambiente, criticidade, situacao), page, size));
    }

    @GetMapping("/{id}")
    @PreAuthorize(LEITURA)
    @Operation(summary = "Consulta um sistema. 404 se não existir, tiver sido excluído ou for de outra organização")
    SistemaDetalhe buscar(@PathVariable UUID id) {
        return sistemas.buscar(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(ESCRITA)
    @Operation(summary = "Cadastra um sistema")
    SistemaDetalhe criar(
            @Valid @RequestBody NovoSistemaRequisicao d, @AuthenticationPrincipal UsuarioAutenticado ator) {
        return sistemas.criar(
                new DadosSistema(d.nome(), d.descricao(), d.arquitetura(), d.ambiente(), d.criticidade()), ator);
    }

    @PatchMapping("/{id}")
    @PreAuthorize(ESCRITA)
    @Operation(summary = "Altera os campos informados. Arquitetura em branco apaga o valor. "
            + "409 em conflito de versão")
    SistemaDetalhe alterar(
            @PathVariable UUID id,
            @Valid @RequestBody AlteracaoSistemaRequisicao d,
            @AuthenticationPrincipal UsuarioAutenticado ator) {
        return sistemas.alterar(
                id, d.versao(),
                new DadosSistema(d.nome(), d.descricao(), d.arquitetura(), d.ambiente(), d.criticidade()), ator);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(ESCRITA)
    @Operation(summary = "Exclusão lógica. 409 em conflito de versão ou se outro sistema depender deste, "
            + "caso em que a resposta lista os dependentes")
    void excluir(
            @PathVariable UUID id, @RequestParam long versao, @AuthenticationPrincipal UsuarioAutenticado ator) {
        sistemas.excluir(id, versao, ator);
    }
}
