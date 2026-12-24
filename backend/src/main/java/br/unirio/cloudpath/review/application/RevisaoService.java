package br.unirio.cloudpath.review.application;

import br.unirio.cloudpath.assessment.application.AvaliacaoService;
import br.unirio.cloudpath.assessment.application.AvaliacaoService.AvaliacaoDetalhe;
import br.unirio.cloudpath.assessment.domain.StatusAvaliacao;
import br.unirio.cloudpath.audit.AcaoAuditada;
import br.unirio.cloudpath.audit.RegistroAuditoria;
import br.unirio.cloudpath.decisionmodel.domain.Estrategia;
import br.unirio.cloudpath.decisionmodel.domain.Resultado.Passo;
import br.unirio.cloudpath.review.domain.DecisaoGestor;
import br.unirio.cloudpath.review.domain.PreRequisitoRegistrado;
import br.unirio.cloudpath.review.domain.RegrasDeAprovacao;
import br.unirio.cloudpath.review.domain.RevisaoGerencial;
import br.unirio.cloudpath.review.domain.SituacaoAprovacao;
import br.unirio.cloudpath.review.domain.TipoPreRequisito;
import br.unirio.cloudpath.review.infrastructure.RevisaoRepository;
import br.unirio.cloudpath.shared.seguranca.Perfil;
import br.unirio.cloudpath.shared.seguranca.UsuarioAutenticado;
import br.unirio.cloudpath.shared.web.ApiException;
import br.unirio.cloudpath.shared.web.CodigoErro;
import br.unirio.cloudpath.shared.web.DadosInvalidosException;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Revisão gerencial de uma avaliação concluída (RF12) e relatório (RF13). Aprovar registra uma decisão: nada é
 * desativado nem migrado.
 */
@Service
public class RevisaoService {

    /**
     * @param versao      quantidade de revisões já registradas, a informar na próxima
     * @param podeRevisar quem consulta é gestor, não é o autor e o sistema continua no inventário
     * @param revisoes    da mais recente, que vale, à mais antiga
     */
    public record Aprovacao(
            SituacaoAprovacao situacao, int versao, boolean podeRevisar, List<PreRequisitoAprovacao> preRequisitos,
            List<RevisaoGerencial> revisoes) {}

    /**
     * @param exigido   para a estratégia aprovada ou, antes da revisão, para a recomendada
     * @param registros do mais recente, que vale, ao mais antigo
     */
    public record PreRequisitoAprovacao(
            TipoPreRequisito tipo, boolean exigido, List<PreRequisitoRegistrado> registros) {}

    public record RelatorioAvaliacao(Instant emitidoEm, AvaliacaoDetalhe avaliacao, Aprovacao aprovacao) {}

    private static final String RECURSO = "AVALIACAO";

    private final AvaliacaoService avaliacoes;
    private final RevisaoRepository revisoes;
    private final RegistroAuditoria auditoria;
    private final Clock relogio;

    RevisaoService(
            AvaliacaoService avaliacoes, RevisaoRepository revisoes, RegistroAuditoria auditoria, Clock relogio) {
        this.avaliacoes = avaliacoes;
        this.revisoes = revisoes;
        this.auditoria = auditoria;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public Aprovacao consultar(UUID avaliacaoId, UsuarioAutenticado ator) {
        return montar(concluida(avaliacaoId, ator), ator);
    }

    @Transactional(readOnly = true)
    public RelatorioAvaliacao relatorio(UUID avaliacaoId, UsuarioAutenticado ator) {
        var a = concluida(avaliacaoId, ator);
        return new RelatorioAvaliacao(relogio.instant(), a, montar(a, ator));
    }

    /**
     * Acrescenta uma revisão; a recomendação e as revisões anteriores não mudam (RN05).
     *
     * @param versao      quantidade de revisões que o gestor viu
     * @param alternativa nula ao confirmar
     */
    @Transactional
    public Aprovacao revisar(
            UUID avaliacaoId, int versao, DecisaoGestor decisao, Estrategia alternativa, String motivo,
            UsuarioAutenticado ator) {
        var a = avaliacoes.buscar(avaliacaoId, ator);
        exigirOutraPessoa(a, ator);
        exigirAlteravel(a);
        if (revisoes.revisoes(avaliacaoId).size() != versao) {
            throw new ApiException(CodigoErro.CONFLITO_DE_VERSAO);
        }
        String texto = opcional(motivo);
        var recomendada = a.recomendacao().estrategia();
        validar(decisao, alternativa, texto, recomendada);
        exigirPreRequisitos(a, alternativa == null ? recomendada : alternativa);
        try {
            revisoes.revisar(avaliacaoId, versao + 1, ator.id(), decisao, alternativa, texto, relogio.instant());
        } catch (DuplicateKeyException e) {
            throw new ApiException(CodigoErro.CONFLITO_DE_VERSAO);
        }
        auditoria.registrar(AcaoAuditada.REVISAO_REGISTRADA, ator.id(), RECURSO, avaliacaoId);
        return montar(a, ator);
    }

    /** O registro anterior do mesmo tipo é mantido, e vale o novo. O autor não analisa a restrição (D3). */
    @Transactional
    public Aprovacao registrar(
            UUID avaliacaoId, TipoPreRequisito tipo, String descricao, String evidencia, UsuarioAutenticado ator) {
        var a = avaliacoes.buscar(avaliacaoId, ator);
        if (tipo == TipoPreRequisito.ANALISE_RESTRICAO) {
            exigirOutraPessoa(a, ator);
        }
        exigirAlteravel(a);
        revisoes.registrar(avaliacaoId, tipo, descricao.strip(), opcional(evidencia), ator.id(), relogio.instant());
        auditoria.registrar(AcaoAuditada.PRE_REQUISITO_REGISTRADO, ator.id(), RECURSO, avaliacaoId);
        return montar(a, ator);
    }

    private AvaliacaoDetalhe concluida(UUID id, UsuarioAutenticado ator) {
        var a = avaliacoes.buscar(id, ator);
        exigirConcluida(a);
        return a;
    }

    private static void exigirConcluida(AvaliacaoDetalhe a) {
        if (a.status() != StatusAvaliacao.CONCLUIDA) {
            throw new ApiException(CodigoErro.AVALIACAO_NAO_CONCLUIDA);
        }
    }

    private static void exigirAlteravel(AvaliacaoDetalhe a) {
        exigirConcluida(a);
        if (a.sistema().excluido()) {
            throw new ApiException(CodigoErro.SISTEMA_EXCLUIDO);
        }
    }

    /** RN11. */
    private static void exigirOutraPessoa(AvaliacaoDetalhe a, UsuarioAutenticado ator) {
        if (a.autor().id().equals(ator.id())) {
            throw new ApiException(CodigoErro.AUTOR_NAO_REVISA);
        }
    }

    private static void validar(
            DecisaoGestor decisao, Estrategia alternativa, String motivo, Estrategia recomendada) {
        if (decisao == DecisaoGestor.CONFIRMA) {
            if (alternativa != null) {
                throw new DadosInvalidosException("estrategiaAlternativa", "só pode ser informada ao divergir");
            }
            return;
        }
        if (alternativa == null) {
            throw new DadosInvalidosException("estrategiaAlternativa", "é obrigatória ao divergir");
        }
        if (alternativa == recomendada) {
            throw new DadosInvalidosException("estrategiaAlternativa", "deve ser diferente da recomendada");
        }
        if (motivo == null) {
            throw new DadosInvalidosException("motivo", "é obrigatório ao divergir");
        }
    }

    private void exigirPreRequisitos(AvaliacaoDetalhe a, Estrategia estrategia) {
        var registrados = revisoes.preRequisitos(a.id()).stream().map(PreRequisitoRegistrado::tipo)
                .collect(Collectors.toSet());
        var pendencias = exigidos(a, estrategia).stream().filter(t -> !registrados.contains(t)).toList();
        if (!pendencias.isEmpty()) {
            throw new PreRequisitoPendenteException(pendencias);
        }
    }

    private static Set<TipoPreRequisito> exigidos(AvaliacaoDetalhe a, Estrategia estrategia) {
        var caminho = a.resultado().caminho().stream().map(c -> new Passo(c.criterio(), c.resposta())).toList();
        return RegrasDeAprovacao.exigidos(estrategia, a.restricao(), caminho);
    }

    private Aprovacao montar(AvaliacaoDetalhe a, UsuarioAutenticado ator) {
        var historico = revisoes.revisoes(a.id());
        var vigente = historico.isEmpty() ? null : historico.getFirst();
        var emAnalise = vigente == null || vigente.estrategiaAlternativa() == null
                ? a.recomendacao().estrategia()
                : vigente.estrategiaAlternativa();
        var exigidos = exigidos(a, emAnalise);
        var registros = revisoes.preRequisitos(a.id()).stream()
                .collect(Collectors.groupingBy(PreRequisitoRegistrado::tipo));
        var preRequisitos = Arrays.stream(TipoPreRequisito.values())
                .map(t -> new PreRequisitoAprovacao(t, exigidos.contains(t), registros.getOrDefault(t, List.of())))
                .toList();
        boolean podeRevisar = ator.perfis().contains(Perfil.GESTOR) && !a.autor().id().equals(ator.id())
                && !a.sistema().excluido();
        return new Aprovacao(
                situacao(vigente, preRequisitos), historico.size(), podeRevisar, preRequisitos, historico);
    }

    private static SituacaoAprovacao situacao(RevisaoGerencial vigente, List<PreRequisitoAprovacao> preRequisitos) {
        if (vigente != null) {
            return vigente.decisao() == DecisaoGestor.CONFIRMA
                    ? SituacaoAprovacao.CONFIRMADA
                    : SituacaoAprovacao.DIVERGENTE;
        }
        return preRequisitos.stream().anyMatch(p -> p.exigido() && p.registros().isEmpty())
                ? SituacaoAprovacao.BLOQUEADA
                : SituacaoAprovacao.AGUARDANDO_REVISAO;
    }

    /** Texto em branco equivale a não informado. */
    private static String opcional(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }
}
