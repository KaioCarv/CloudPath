package br.unirio.cloudpath.decisionmodel.web;

import br.unirio.cloudpath.decisionmodel.application.ModeloService;
import br.unirio.cloudpath.decisionmodel.application.ModeloService.ModeloDetalhe;
import br.unirio.cloudpath.decisionmodel.application.ModeloService.ModeloResumo;
import br.unirio.cloudpath.decisionmodel.application.ModeloService.Validacao;
import br.unirio.cloudpath.decisionmodel.domain.StatusModelo;
import br.unirio.cloudpath.decisionmodel.domain.TabelaDecisao;
import br.unirio.cloudpath.decisionmodel.domain.TabelaDecisao.LinhaCriterio;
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
import java.util.List;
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
@RequestMapping("/api/modelos")
@Tag(name = "Modelos de decisão")
class ModeloController {

    private static final String LEITURA = "hasAnyRole('ADMINISTRADOR', 'ANALISTA', 'GESTOR')";
    private static final String ESCRITA = "hasRole('ADMINISTRADOR')";

    private static final String IDENTIFICADOR = "[A-Za-z0-9][A-Za-z0-9._-]{2,59}";
    private static final String MENSAGEM_IDENTIFICADOR =
            "deve ter de 3 a 60 caracteres: letras sem acento, números, ponto, hífen ou sublinhado";
    private static final String CODIGO = "DC[1-9][0-9]{0,2}";
    private static final String MENSAGEM_CODIGO = "deve ser DC seguido de um número de 1 a 999";

    record NovoModeloRequisicao(
            @NotNull @Pattern(regexp = IDENTIFICADOR, message = MENSAGEM_IDENTIFICADOR) String identificador,
            @NotNull @Size(max = 2000) @Pattern(regexp = Texto.OBRIGATORIO_VARIAS_LINHAS,
                    message = Texto.MENSAGEM_OBRIGATORIO_VARIAS_LINHAS) String descricao,
            @NotNull UUID modeloBaseId) {}

    record AlteracaoModeloRequisicao(
            @NotNull Long versao,
            @Pattern(regexp = IDENTIFICADOR, message = MENSAGEM_IDENTIFICADOR) String identificador,
            @Size(max = 2000) @Pattern(regexp = Texto.OBRIGATORIO_VARIAS_LINHAS,
                    message = Texto.MENSAGEM_OBRIGATORIO_VARIAS_LINHAS) String descricao,
            @Valid ArvoreRequisicao arvore) {}

    record ArvoreRequisicao(
            @Pattern(regexp = CODIGO, message = MENSAGEM_CODIGO) String inicial,
            @NotNull @Size(max = 50) List<@NotNull @Valid CriterioRequisicao> criterios) {

        TabelaDecisao paraTabela() {
            return new TabelaDecisao(inicial, criterios.stream()
                    .map(c -> new LinhaCriterio(c.codigo(), c.dimensao().strip(), c.pergunta().strip(), c.sim(), c.nao()))
                    .toList());
        }
    }

    record CriterioRequisicao(
            @NotNull @Pattern(regexp = CODIGO, message = MENSAGEM_CODIGO) String codigo,
            @NotNull @Size(max = 80) @Pattern(regexp = Texto.OBRIGATORIO, message = Texto.MENSAGEM_OBRIGATORIO)
                    String dimensao,
            @NotNull @Size(max = 500) @Pattern(regexp = Texto.OBRIGATORIO, message = Texto.MENSAGEM_OBRIGATORIO)
                    String pergunta,
            @Size(max = 20) String sim,
            @Size(max = 20) String nao) {}

    record PublicacaoRequisicao(@NotNull Long versao) {}

    private final ModeloService modelos;

    ModeloController(ModeloService modelos) {
        this.modelos = modelos;
    }

    @GetMapping
    @PreAuthorize(LEITURA)
    @Operation(summary = "Lista o modelo global e os da organização, do mais recente ao mais antigo. "
            + "Rascunhos só aparecem para o administrador")
    PaginaResposta<ModeloResumo> listar(
            @RequestParam(required = false) StatusModelo status,
            @RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @AuthenticationPrincipal UsuarioAutenticado ator) {
        return PaginaResposta.de(modelos.listar(status, page, size, ator));
    }

    @GetMapping("/{id}")
    @PreAuthorize(LEITURA)
    @Operation(summary = "Consulta um modelo e sua árvore, um critério por linha. "
            + "404 se não existir, for de outra organização ou for rascunho e o perfil não for administrador")
    ModeloDetalhe buscar(@PathVariable UUID id, @AuthenticationPrincipal UsuarioAutenticado ator) {
        return modelos.buscar(id, ator);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(ESCRITA)
    @Operation(summary = "Cria um rascunho da organização a partir de uma versão publicada")
    ModeloDetalhe criar(
            @Valid @RequestBody NovoModeloRequisicao d, @AuthenticationPrincipal UsuarioAutenticado ator) {
        return modelos.criar(d.identificador(), d.descricao(), d.modeloBaseId(), ator);
    }

    @PatchMapping("/{id}")
    @PreAuthorize(ESCRITA)
    @Operation(summary = "Altera os campos informados do rascunho. A árvore é substituída por inteiro e pode ficar "
            + "incompleta. 409 em conflito de versão ou se o modelo estiver publicado")
    ModeloDetalhe alterar(
            @PathVariable UUID id,
            @Valid @RequestBody AlteracaoModeloRequisicao d,
            @AuthenticationPrincipal UsuarioAutenticado ator) {
        return modelos.alterar(
                id, d.versao(), d.identificador(), d.descricao(),
                d.arvore() == null ? null : d.arvore().paraTabela(), ator);
    }

    @PostMapping("/{id}/validar")
    @PreAuthorize(ESCRITA)
    @Operation(summary = "Aponta o que impede a publicação, sem alterar o modelo")
    Validacao validar(@PathVariable UUID id) {
        return modelos.validar(id);
    }

    @PostMapping("/{id}/publicar")
    @PreAuthorize(ESCRITA)
    @Operation(summary = "Publica o rascunho, que se torna imutável. 409 com a lista de problemas se a árvore for "
            + "inválida, em conflito de versão ou se já estiver publicado")
    ModeloDetalhe publicar(
            @PathVariable UUID id,
            @Valid @RequestBody PublicacaoRequisicao d,
            @AuthenticationPrincipal UsuarioAutenticado ator) {
        return modelos.publicar(id, d.versao(), ator);
    }
}
