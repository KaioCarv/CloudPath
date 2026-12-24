package br.unirio.cloudpath.review.web;

import br.unirio.cloudpath.decisionmodel.domain.Estrategia;
import br.unirio.cloudpath.review.application.RevisaoService;
import br.unirio.cloudpath.review.application.RevisaoService.Aprovacao;
import br.unirio.cloudpath.review.application.RevisaoService.RelatorioAvaliacao;
import br.unirio.cloudpath.review.domain.DecisaoGestor;
import br.unirio.cloudpath.review.domain.TipoPreRequisito;
import br.unirio.cloudpath.shared.seguranca.UsuarioAutenticado;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/avaliacoes/{id}")
@Tag(name = "Revisão gerencial")
class RevisaoController {

    private static final String LEITURA = "hasAnyRole('ADMINISTRADOR', 'ANALISTA', 'GESTOR')";
    private static final String GESTOR = "hasRole('GESTOR')";
    private static final String ANALISTA = "hasRole('ANALISTA')";

    record RevisaoRequisicao(
            @NotNull @Min(0) @Max(100_000) Integer versao,
            @NotNull DecisaoGestor decisao,
            Estrategia estrategiaAlternativa,
            @Size(max = 2000) @Pattern(regexp = Texto.VARIAS_LINHAS, message = Texto.MENSAGEM_VARIAS_LINHAS)
                    String motivo) {}

    record PreRequisitoRequisicao(
            @NotNull @Size(max = 4000)
                    @Pattern(
                            regexp = Texto.OBRIGATORIO_VARIAS_LINHAS,
                            message = Texto.MENSAGEM_OBRIGATORIO_VARIAS_LINHAS)
                    String descricao,
            @Size(max = 1000) @Pattern(regexp = Texto.VARIAS_LINHAS, message = Texto.MENSAGEM_VARIAS_LINHAS)
                    String evidencia) {}

    private final RevisaoService revisoes;

    RevisaoController(RevisaoService revisoes) {
        this.revisoes = revisoes;
    }

    @GetMapping("/revisoes")
    @PreAuthorize(LEITURA)
    @Operation(summary = "Situação de aprovação, pré-requisitos e revisões, da mais recente à mais antiga. 409 se a "
            + "avaliação não estiver concluída")
    Aprovacao consultar(@PathVariable UUID id, @AuthenticationPrincipal UsuarioAutenticado ator) {
        return revisoes.consultar(id, ator);
    }

    @PostMapping("/revisoes")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(GESTOR)
    @Operation(summary = "Registra a revisão gerencial. A recomendação e as revisões anteriores não mudam. 403 se o "
            + "gestor for o autor. 409 se houver pré-requisito pendente para a estratégia, listado em pendencias, em "
            + "conflito de versão, se a avaliação não estiver concluída ou se o sistema tiver sido excluído")
    Aprovacao revisar(
            @PathVariable UUID id,
            @Valid @RequestBody RevisaoRequisicao d,
            @AuthenticationPrincipal UsuarioAutenticado ator) {
        return revisoes.revisar(id, d.versao(), d.decisao(), d.estrategiaAlternativa(), d.motivo(), ator);
    }

    @PostMapping("/pre-requisitos/analise-restricao")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(GESTOR)
    @Operation(summary = "Registra o parecer sobre a restrição legal ou contratual. 403 se o gestor for o autor. 409 "
            + "se a avaliação não estiver concluída ou se o sistema tiver sido excluído")
    Aprovacao analisarRestricao(
            @PathVariable UUID id,
            @Valid @RequestBody PreRequisitoRequisicao d,
            @AuthenticationPrincipal UsuarioAutenticado ator) {
        return revisoes.registrar(id, TipoPreRequisito.ANALISE_RESTRICAO, d.descricao(), d.evidencia(), ator);
    }

    @PostMapping("/pre-requisitos/plano-desativacao")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(ANALISTA)
    @Operation(summary = "Registra o plano de desativação, em texto ou referência, exigido para aprovar Retire. 409 "
            + "se a avaliação não estiver concluída ou se o sistema tiver sido excluído")
    Aprovacao planejarDesativacao(
            @PathVariable UUID id,
            @Valid @RequestBody PreRequisitoRequisicao d,
            @AuthenticationPrincipal UsuarioAutenticado ator) {
        return revisoes.registrar(id, TipoPreRequisito.PLANO_DESATIVACAO, d.descricao(), d.evidencia(), ator);
    }

    @PostMapping("/pre-requisitos/verificacao-dependencias")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(ANALISTA)
    @Operation(summary = "Registra a verificação das dependências, exigida para aprovar Retire. 409 se a avaliação "
            + "não estiver concluída ou se o sistema tiver sido excluído")
    Aprovacao verificarDependencias(
            @PathVariable UUID id,
            @Valid @RequestBody PreRequisitoRequisicao d,
            @AuthenticationPrincipal UsuarioAutenticado ator) {
        return revisoes.registrar(id, TipoPreRequisito.VERIFICACAO_DEPENDENCIAS, d.descricao(), d.evidencia(), ator);
    }

    @GetMapping("/relatorio")
    @PreAuthorize(LEITURA)
    @Operation(summary = "Relatório da avaliação concluída: ativo, modelo, respostas, caminho, recomendação, "
            + "pré-requisitos e revisões. 409 se a avaliação não estiver concluída")
    RelatorioAvaliacao relatorio(@PathVariable UUID id, @AuthenticationPrincipal UsuarioAutenticado ator) {
        return revisoes.relatorio(id, ator);
    }
}
