package br.unirio.cloudpath.assessment.web;

import br.unirio.cloudpath.assessment.application.AvaliacaoService;
import br.unirio.cloudpath.assessment.application.AvaliacaoService.AvaliacaoDetalhe;
import br.unirio.cloudpath.assessment.application.AvaliacaoService.AvaliacaoResumo;
import br.unirio.cloudpath.assessment.application.AvaliacaoService.ResultadoAvaliacao;
import br.unirio.cloudpath.assessment.domain.FiltroAvaliacoes;
import br.unirio.cloudpath.assessment.domain.RestricaoConhecida;
import br.unirio.cloudpath.assessment.domain.StatusAvaliacao;
import br.unirio.cloudpath.decisionmodel.domain.Resposta;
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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@Tag(name = "Avaliações")
class AvaliacaoController {

    private static final String LEITURA = "hasAnyRole('ADMINISTRADOR', 'ANALISTA', 'GESTOR')";
    private static final String ESCRITA = "hasRole('ANALISTA')";

    record NovaAvaliacaoRequisicao(@NotNull UUID modeloId) {}

    record RespostaRequisicao(
            @NotNull Long versao,
            @NotNull Resposta valor,
            @Size(max = 2000) @Pattern(regexp = Texto.VARIAS_LINHAS, message = Texto.MENSAGEM_VARIAS_LINHAS)
                    String justificativa,
            @Size(max = 1000) @Pattern(regexp = Texto.VARIAS_LINHAS, message = Texto.MENSAGEM_VARIAS_LINHAS)
                    String evidencia) {}

    record ConclusaoRequisicao(
            @NotNull Long versao,
            @NotNull RestricaoConhecida restricaoConhecida,
            @Size(max = 2000) @Pattern(regexp = Texto.VARIAS_LINHAS, message = Texto.MENSAGEM_VARIAS_LINHAS)
                    String restricaoDescricao) {}

    private final AvaliacaoService avaliacoes;

    AvaliacaoController(AvaliacaoService avaliacoes) {
        this.avaliacoes = avaliacoes;
    }

    @GetMapping("/avaliacoes")
    @PreAuthorize(LEITURA)
    @Operation(summary = "Lista as avaliações da organização, da mais recente à mais antiga")
    PaginaResposta<AvaliacaoResumo> listar(
            @RequestParam(required = false) UUID sistemaId,
            @RequestParam(required = false) StatusAvaliacao status,
            @RequestParam(required = false) SituacaoAvaliacao situacao,
            @RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PaginaResposta.de(avaliacoes.listar(new FiltroAvaliacoes(sistemaId, status, situacao), page, size));
    }

    @GetMapping("/sistemas/{id}/avaliacoes")
    @PreAuthorize(LEITURA)
    @Operation(summary = "Lista as avaliações de um sistema, da mais recente à mais antiga")
    PaginaResposta<AvaliacaoResumo> listarDoSistema(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PaginaResposta.de(avaliacoes.listarDoSistema(id, page, size));
    }

    @PostMapping("/sistemas/{id}/avaliacoes")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(ESCRITA)
    @Operation(summary = "Cria um rascunho de avaliação do sistema com uma versão publicada do modelo. "
            + "404 se o sistema ou o modelo não existir, não for visível ou, no caso do modelo, não estiver publicado")
    AvaliacaoDetalhe criar(
            @PathVariable UUID id,
            @Valid @RequestBody NovaAvaliacaoRequisicao d,
            @AuthenticationPrincipal UsuarioAutenticado ator) {
        return avaliacoes.criar(id, d.modeloId(), ator);
    }

    @GetMapping("/avaliacoes/{id}")
    @PreAuthorize(LEITURA)
    @Operation(summary = "Consulta uma avaliação, com o caminho percorrido e o próximo critério ou a estratégia")
    AvaliacaoDetalhe buscar(@PathVariable UUID id, @AuthenticationPrincipal UsuarioAutenticado ator) {
        return avaliacoes.buscar(id, ator);
    }

    @GetMapping("/avaliacoes/{id}/proximo")
    @PreAuthorize(LEITURA)
    @Operation(summary = "Próximo critério a responder ou, com o caminho completo, a estratégia")
    ResultadoAvaliacao proximo(@PathVariable UUID id) {
        return avaliacoes.proximo(id);
    }

    @PutMapping("/avaliacoes/{id}/respostas/{dc}")
    @PreAuthorize(ESCRITA)
    @Operation(summary = "Grava a resposta a um critério do caminho ou ao próximo. Mudar o valor invalida as respostas "
            + "posteriores. 403 se quem responde não for o autor. 409 em conflito de versão, se a avaliação estiver "
            + "concluída, se o critério estiver fora do caminho ou se o sistema tiver sido excluído")
    AvaliacaoDetalhe responder(
            @PathVariable UUID id,
            @PathVariable @Size(max = 20) String dc,
            @Valid @RequestBody RespostaRequisicao d,
            @AuthenticationPrincipal UsuarioAutenticado ator) {
        return avaliacoes.responder(id, dc, d.versao(), d.valor(), d.justificativa(), d.evidencia(), ator);
    }

    @PostMapping("/avaliacoes/{id}/concluir")
    @PreAuthorize(ESCRITA)
    @Operation(summary = "Registra a recomendação e a declaração sobre restrição legal ou contratual, que não altera o "
            + "resultado, e torna a avaliação imutável. 403 se não for o autor. 409 se houver "
            + "critério pendente, indicado em proximo, em conflito de versão, se já estiver concluída ou se o sistema "
            + "tiver sido excluído")
    AvaliacaoDetalhe concluir(
            @PathVariable UUID id,
            @Valid @RequestBody ConclusaoRequisicao d,
            @AuthenticationPrincipal UsuarioAutenticado ator) {
        return avaliacoes.concluir(id, d.versao(), d.restricaoConhecida(), d.restricaoDescricao(), ator);
    }
}
