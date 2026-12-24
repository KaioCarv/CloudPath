package br.unirio.cloudpath.assessment.application;

import br.unirio.cloudpath.assessment.domain.Avaliacao;
import br.unirio.cloudpath.assessment.domain.Avaliacao.AutorAvaliacao;
import br.unirio.cloudpath.assessment.domain.Avaliacao.SistemaAvaliado;
import br.unirio.cloudpath.assessment.domain.FiltroAvaliacoes;
import br.unirio.cloudpath.assessment.domain.Questionario;
import br.unirio.cloudpath.assessment.domain.Recomendacao;
import br.unirio.cloudpath.assessment.domain.RespostaRegistrada;
import br.unirio.cloudpath.assessment.domain.RestricaoConhecida;
import br.unirio.cloudpath.assessment.domain.RestricaoDeclarada;
import br.unirio.cloudpath.assessment.domain.StatusAvaliacao;
import br.unirio.cloudpath.assessment.infrastructure.AvaliacaoRepository;
import br.unirio.cloudpath.audit.AcaoAuditada;
import br.unirio.cloudpath.audit.RegistroAuditoria;
import br.unirio.cloudpath.decisionmodel.application.MotorDecisaoService;
import br.unirio.cloudpath.decisionmodel.domain.Estrategia;
import br.unirio.cloudpath.decisionmodel.domain.ModeloExecutavel;
import br.unirio.cloudpath.decisionmodel.domain.Resposta;
import br.unirio.cloudpath.decisionmodel.domain.Resultado;
import br.unirio.cloudpath.inventory.application.RetratoService;
import br.unirio.cloudpath.inventory.domain.RetratoSistema;
import br.unirio.cloudpath.inventory.domain.SituacaoAvaliacao;
import br.unirio.cloudpath.shared.seguranca.Perfil;
import br.unirio.cloudpath.shared.seguranca.UsuarioAutenticado;
import br.unirio.cloudpath.shared.tenant.ContextoOrganizacao;
import br.unirio.cloudpath.shared.web.ApiException;
import br.unirio.cloudpath.shared.web.CodigoErro;
import br.unirio.cloudpath.shared.web.DadosInvalidosException;
import br.unirio.cloudpath.shared.web.RecursoNaoEncontradoException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Avaliação de um sistema por uma versão do modelo (RF06 a RF08, RF10). Só o autor a altera (decisão D4). */
@Service
public class AvaliacaoService {

    public record ModeloAplicado(UUID id, String identificador) {}

    public record AvaliacaoResumo(
            UUID id, SistemaAvaliado sistema, ModeloAplicado modelo, AutorAvaliacao autor, StatusAvaliacao status,
            SituacaoAvaliacao situacao, Instant criadaEm, Instant atualizadaEm, Instant concluidaEm) {}

    /**
     * @param editavel      quem consulta é o autor e ainda pode responder
     * @param ativo         dados do sistema na criação ou, depois de concluída, na conclusão
     * @param ativoAlterado em rascunho, o cadastro do sistema mudou desde a criação da avaliação
     * @param restricao     nula até a conclusão e em avaliações concluídas antes de a declaração existir
     * @param recomendacao  nula até a conclusão
     */
    public record AvaliacaoDetalhe(
            UUID id, SistemaAvaliado sistema, ModeloAplicado modelo, AutorAvaliacao autor, StatusAvaliacao status,
            Instant criadaEm, Instant atualizadaEm, Instant concluidaEm, long versao, boolean editavel,
            RetratoSistema ativo, boolean ativoAlterado, ResultadoAvaliacao resultado,
            RestricaoDeclarada restricao, RecomendacaoRegistrada recomendacao) {}

    /** Contrato do PDF, seção 12. Ou há estratégia, ou há próximo critério. */
    public record ResultadoAvaliacao(
            Resultado.Status status, Estrategia estrategia, String modelo, List<CriterioRespondido> caminho,
            ProximoCriterio proximo) {}

    public record CriterioRespondido(
            String criterio, String dimensao, String pergunta, Resposta resposta, String justificativa,
            String evidencia, Instant respondidaEm) {}

    /** @param registro resposta DESCONHECIDO vigente ou resposta invalidada, para conferência; não vale no motor */
    public record ProximoCriterio(
            String criterio, String dimensao, String pergunta, RespostaRegistrada registro) {}

    public record RecomendacaoRegistrada(Estrategia estrategia, String justificativa, Instant criadaEm) {}

    private static final String RECURSO = "AVALIACAO";

    private final AvaliacaoRepository avaliacoes;
    private final MotorDecisaoService modelos;
    private final RetratoService retratos;
    private final RegistroAuditoria auditoria;
    private final Clock relogio;

    AvaliacaoService(
            AvaliacaoRepository avaliacoes,
            MotorDecisaoService modelos,
            RetratoService retratos,
            RegistroAuditoria auditoria,
            Clock relogio) {
        this.avaliacoes = avaliacoes;
        this.modelos = modelos;
        this.retratos = retratos;
        this.auditoria = auditoria;
        this.relogio = relogio;
    }

    /** Inclui avaliações de sistemas já excluídos, que são histórico. */
    @Transactional(readOnly = true)
    public Page<AvaliacaoResumo> listar(FiltroAvaliacoes filtro, int pagina, int tamanho) {
        var pedido = PageRequest.of(pagina, tamanho);
        var itens = avaliacoes.listar(filtro, pedido.getOffset(), tamanho).stream()
                .map(a -> new AvaliacaoResumo(
                        a.id(), a.sistema(), modelo(a), a.autor(), a.status(), a.situacao(), a.criadaEm(),
                        a.atualizadaEm(), a.concluidaEm()))
                .toList();
        return new PageImpl<>(itens, pedido, avaliacoes.contar(filtro));
    }

    @Transactional(readOnly = true)
    public Page<AvaliacaoResumo> listarDoSistema(UUID sistemaId, int pagina, int tamanho) {
        retratos.retratar(sistemaId).orElseThrow(RecursoNaoEncontradoException::new);
        return listar(new FiltroAvaliacoes(sistemaId, null, null), pagina, tamanho);
    }

    @Transactional(readOnly = true)
    public AvaliacaoDetalhe buscar(UUID id, UsuarioAutenticado ator) {
        return detalhar(id, ator);
    }

    @Transactional(readOnly = true)
    public ResultadoAvaliacao proximo(UUID id) {
        return apresentar(obter(id));
    }

    @Transactional
    public AvaliacaoDetalhe criar(UUID sistemaId, UUID modeloId, UsuarioAutenticado ator) {
        var retrato = retratos.retratarParaVincular(sistemaId).orElseThrow(RecursoNaoEncontradoException::new);
        modelos.carregar(modeloId);
        UUID id = UUID.randomUUID();
        avaliacoes.inserir(
                id, ContextoOrganizacao.obrigatoria(), sistemaId, modeloId, ator.id(), retrato, relogio.instant());
        auditoria.registrar(AcaoAuditada.AVALIACAO_CRIADA, ator.id(), RECURSO, id);
        return detalhar(id, ator);
    }

    /** Substitui a resposta inteira. Mudar o valor invalida as respostas posteriores (RN03); mudar só o texto, não. */
    @Transactional
    public AvaliacaoDetalhe responder(
            UUID id, String criterio, long versao, Resposta valor, String justificativa, String evidencia,
            UsuarioAutenticado ator) {
        var a = obterParaAlterar(id, versao, ator);
        var modelo = modelos.carregar(a.modeloId());
        if (!modelo.criterios().containsKey(criterio)) {
            throw new RecursoNaoEncontradoException();
        }
        var respostas = avaliacoes.respostas(id);
        var questionario = new Questionario(modelo.motor(), respostas);
        if (!questionario.aceita(criterio)) {
            throw new ApiException(CodigoErro.CRITERIO_FORA_DO_CAMINHO);
        }
        String texto = opcional(justificativa);
        String referencia = opcional(evidencia);
        boolean igual = respostas.stream().anyMatch(r -> r.criterio().equals(criterio) && !r.invalidada()
                && r.valor() == valor && Objects.equals(r.justificativa(), texto)
                && Objects.equals(r.evidencia(), referencia));
        if (!igual) {
            var agora = relogio.instant();
            avaliacoes.invalidar(id, questionario.invalidadasPor(criterio, valor), agora);
            avaliacoes.responder(id, criterio, valor, texto, referencia, agora);
            avaliacoes.tocar(id, agora);
            auditoria.registrar(AcaoAuditada.RESPOSTA_REGISTRADA, ator.id(), RECURSO, id);
        }
        return detalhar(id, ator);
    }

    /**
     * Grava a recomendação e congela a avaliação, com os dados do ativo neste instante. A restrição declarada não
     * influencia o resultado (D3).
     */
    @Transactional
    public AvaliacaoDetalhe concluir(
            UUID id, long versao, RestricaoConhecida conhecida, String descricaoDaRestricao, UsuarioAutenticado ator) {
        var a = obterParaAlterar(id, versao, ator);
        var restricao = declarar(conhecida, opcional(descricaoDaRestricao));
        var modelo = modelos.carregar(a.modeloId());
        var resultado = new Questionario(modelo.motor(), avaliacoes.respostas(id)).resultado();
        if (resultado.status() == Resultado.Status.PENDENTE) {
            throw new AvaliacaoPendenteException(resultado.proximo());
        }
        var retrato = retratos.retratarParaVincular(a.sistema().id())
                .orElseThrow(() -> new ApiException(CodigoErro.SISTEMA_EXCLUIDO));
        avaliacoes.concluir(
                id, retrato, Recomendacao.de(resultado, modelo.identificador(), relogio.instant()), restricao);
        auditoria.registrar(AcaoAuditada.AVALIACAO_CONCLUIDA, ator.id(), RECURSO, id);
        return detalhar(id, ator);
    }

    private static RestricaoDeclarada declarar(RestricaoConhecida conhecida, String descricao) {
        if ((conhecida == RestricaoConhecida.SIM) == (descricao == null)) {
            throw new DadosInvalidosException("restricaoDescricao", descricao == null
                    ? "é obrigatória quando há restrição conhecida"
                    : "só pode ser informada quando há restrição conhecida");
        }
        return new RestricaoDeclarada(conhecida, descricao);
    }

    private Avaliacao obter(UUID id) {
        return avaliacoes.buscar(id).orElseThrow(RecursoNaoEncontradoException::new);
    }

    private Avaliacao obterParaAlterar(UUID id, long versao, UsuarioAutenticado ator) {
        var a = avaliacoes.buscarParaAlterar(id).orElseThrow(RecursoNaoEncontradoException::new);
        if (!a.autor().id().equals(ator.id())) {
            throw new ApiException(CodigoErro.SOMENTE_O_AUTOR);
        }
        if (a.concluida()) {
            throw new ApiException(CodigoErro.AVALIACAO_CONCLUIDA);
        }
        if (a.sistema().excluido()) {
            throw new ApiException(CodigoErro.SISTEMA_EXCLUIDO);
        }
        if (a.versao() != versao) {
            throw new ApiException(CodigoErro.CONFLITO_DE_VERSAO);
        }
        return a;
    }

    private AvaliacaoDetalhe detalhar(UUID id, UsuarioAutenticado ator) {
        var a = obter(id);
        var ativo = avaliacoes.snapshot(id);
        boolean alterado = !a.concluida()
                && retratos.retratar(a.sistema().id()).filter(atual -> !atual.equals(ativo)).isPresent();
        boolean editavel = !a.concluida() && !a.sistema().excluido() && a.autor().id().equals(ator.id())
                && ator.perfis().contains(Perfil.ANALISTA);
        var recomendacao = avaliacoes.recomendacao(id)
                .map(r -> new RecomendacaoRegistrada(r.estrategia(), r.justificativa(), r.criadaEm()))
                .orElse(null);
        return new AvaliacaoDetalhe(
                a.id(), a.sistema(), modelo(a), a.autor(), a.status(), a.criadaEm(), a.atualizadaEm(),
                a.concluidaEm(), a.versao(), editavel, ativo, alterado, apresentar(a), a.restricao(),
                recomendacao);
    }

    /** Em avaliação concluída vale o resultado registrado, e não uma nova execução. */
    private ResultadoAvaliacao apresentar(Avaliacao a) {
        var modelo = modelos.carregar(a.modeloId());
        var respostas = avaliacoes.respostas(a.id());
        var resultado = avaliacoes.recomendacao(a.id()).map(Recomendacao::resultado)
                .orElseGet(() -> new Questionario(modelo.motor(), respostas).resultado());
        Map<String, RespostaRegistrada> porCriterio = respostas.stream()
                .collect(Collectors.toMap(RespostaRegistrada::criterio, Function.identity()));
        var caminho = resultado.caminho().stream().map(p -> {
            var c = modelo.criterios().get(p.criterio());
            var r = porCriterio.get(p.criterio());
            return new CriterioRespondido(c.codigo(), c.dimensao(), c.pergunta(), p.resposta(), r.justificativa(),
                    r.evidencia(), r.respondidaEm());
        }).toList();
        return new ResultadoAvaliacao(resultado.status(), resultado.estrategia(), modelo.identificador(), caminho,
                proximo(modelo, resultado.proximo(), porCriterio));
    }

    private static ProximoCriterio proximo(
            ModeloExecutavel modelo, String codigo, Map<String, RespostaRegistrada> respostas) {
        if (codigo == null) {
            return null;
        }
        var c = modelo.criterios().get(codigo);
        return new ProximoCriterio(c.codigo(), c.dimensao(), c.pergunta(), respostas.get(codigo));
    }

    private static ModeloAplicado modelo(Avaliacao a) {
        return new ModeloAplicado(a.modeloId(), a.modeloIdentificador());
    }

    /** Texto em branco equivale a não informado. */
    private static String opcional(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }
}
