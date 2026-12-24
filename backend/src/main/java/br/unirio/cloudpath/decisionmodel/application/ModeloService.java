package br.unirio.cloudpath.decisionmodel.application;

import br.unirio.cloudpath.audit.AcaoAuditada;
import br.unirio.cloudpath.audit.RegistroAuditoria;
import br.unirio.cloudpath.decisionmodel.domain.Estrategia;
import br.unirio.cloudpath.decisionmodel.domain.Modelo;
import br.unirio.cloudpath.decisionmodel.domain.Modelo.ModeloBase;
import br.unirio.cloudpath.decisionmodel.domain.Problema;
import br.unirio.cloudpath.decisionmodel.domain.StatusModelo;
import br.unirio.cloudpath.decisionmodel.domain.TabelaDecisao;
import br.unirio.cloudpath.decisionmodel.domain.TabelaDecisao.LinhaCriterio;
import br.unirio.cloudpath.decisionmodel.domain.ValidadorGrafo;
import br.unirio.cloudpath.decisionmodel.infrastructure.ModeloRepository;
import br.unirio.cloudpath.shared.seguranca.Perfil;
import br.unirio.cloudpath.shared.seguranca.UsuarioAutenticado;
import br.unirio.cloudpath.shared.tenant.ContextoOrganizacao;
import br.unirio.cloudpath.shared.web.ApiException;
import br.unirio.cloudpath.shared.web.CodigoErro;
import br.unirio.cloudpath.shared.web.DadosInvalidosException;
import br.unirio.cloudpath.shared.web.RecursoNaoEncontradoException;
import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Versões do modelo de decisão (RF14, ADR 0006). O modelo global e todo modelo publicado são somente leitura;
 * mudar a árvore exige criar outra versão, que pertence à organização.
 */
@Service
public class ModeloService {

    private static final String RECURSO = "MODELO_DECISAO";

    public record ModeloResumo(
            UUID id, String identificador, boolean global, StatusModelo status, Instant publicadoEm) {}

    public record ModeloDetalhe(
            UUID id, String identificador, String descricao, boolean global, ModeloBase base, StatusModelo status,
            Instant publicadoEm, Instant criadoEm, Instant atualizadoEm, long versao, TabelaDecisao arvore) {}

    public record Validacao(boolean valido, List<Problema> problemas) {}

    private final ModeloRepository modelos;
    private final RegistroAuditoria auditoria;
    private final Clock relogio;

    ModeloService(ModeloRepository modelos, RegistroAuditoria auditoria, Clock relogio) {
        this.modelos = modelos;
        this.auditoria = auditoria;
        this.relogio = relogio;
    }

    /** Rascunhos só aparecem para o administrador, que é quem os edita. */
    @Transactional(readOnly = true)
    public Page<ModeloResumo> listar(StatusModelo status, int pagina, int tamanho, UsuarioAutenticado ator) {
        var pedido = PageRequest.of(pagina, tamanho);
        if (status == StatusModelo.RASCUNHO && !veRascunhos(ator)) {
            return Page.empty(pedido);
        }
        var filtro = veRascunhos(ator) ? status : StatusModelo.PUBLICADO;
        var itens = modelos.listar(filtro, pedido.getOffset(), tamanho).stream()
                .map(m -> new ModeloResumo(m.id(), m.identificador(), m.global(), m.status(), m.publicadoEm()))
                .toList();
        return new PageImpl<>(itens, pedido, modelos.contar(filtro));
    }

    @Transactional(readOnly = true)
    public ModeloDetalhe buscar(UUID id, UsuarioAutenticado ator) {
        var m = obter(id);
        if (!m.publicado() && !veRascunhos(ator)) {
            throw new RecursoNaoEncontradoException();
        }
        return detalhar(m);
    }

    /** O rascunho nasce como cópia de uma versão publicada. */
    @Transactional
    public ModeloDetalhe criar(String identificador, String descricao, UUID baseId, UsuarioAutenticado ator) {
        var base = modelos.buscar(baseId).filter(Modelo::publicado).orElseThrow(RecursoNaoEncontradoException::new);
        exigirIdentificadorLivre(identificador, null);
        UUID id = UUID.randomUUID();
        try {
            modelos.inserir(
                    id, ContextoOrganizacao.obrigatoria(), identificador, descricao.strip(), base.id(),
                    relogio.instant());
        } catch (DuplicateKeyException e) {
            throw new ApiException(CodigoErro.IDENTIFICADOR_EM_USO);
        }
        modelos.substituirGrafo(id, modelos.carregarGrafo(base.id()));
        auditoria.registrar(AcaoAuditada.MODELO_CRIADO, ator.id(), RECURSO, id);
        return detalhar(obter(id));
    }

    /** Campo nulo mantém o valor. A árvore, quando informada, é substituída por inteiro. */
    @Transactional
    public ModeloDetalhe alterar(
            UUID id, long versao, String identificador, String descricao, TabelaDecisao arvore,
            UsuarioAutenticado ator) {
        var m = obterRascunho(id, versao);
        String novoIdentificador = identificador == null ? m.identificador() : identificador;
        String novaDescricao = descricao == null ? m.descricao() : descricao.strip();
        var grafoAtual = modelos.carregarGrafo(id);
        var grafo = grafoAtual;
        if (arvore != null) {
            exigirReferenciasExistentes(arvore);
            grafo = arvore.paraGrafo();
        }
        // A ordem das linhas não faz parte do conteúdo.
        boolean mudouArvore = !TabelaDecisao.de(grafo).equals(TabelaDecisao.de(grafoAtual));
        if (mudouArvore || !novoIdentificador.equals(m.identificador()) || !novaDescricao.equals(m.descricao())) {
            exigirIdentificadorLivre(novoIdentificador, id);
            try {
                modelos.alterar(id, novoIdentificador, novaDescricao, relogio.instant());
            } catch (DuplicateKeyException e) {
                throw new ApiException(CodigoErro.IDENTIFICADOR_EM_USO);
            }
            if (mudouArvore) {
                modelos.substituirGrafo(id, grafo);
            }
            auditoria.registrar(AcaoAuditada.MODELO_ALTERADO, ator.id(), RECURSO, id);
        }
        return detalhar(obter(id));
    }

    @Transactional(readOnly = true)
    public Validacao validar(UUID id) {
        obter(id);
        var problemas = ValidadorGrafo.validar(modelos.carregarGrafo(id));
        return new Validacao(problemas.isEmpty(), problemas);
    }

    /** Definitivo: depois de publicado, o modelo não muda nem no banco (ADR 0005). */
    @Transactional
    public ModeloDetalhe publicar(UUID id, long versao, UsuarioAutenticado ator) {
        obterRascunho(id, versao);
        var problemas = ValidadorGrafo.validar(modelos.carregarGrafo(id));
        if (!problemas.isEmpty()) {
            throw new ModeloInvalidoException(problemas);
        }
        modelos.publicar(id, relogio.instant());
        auditoria.registrar(AcaoAuditada.MODELO_PUBLICADO, ator.id(), RECURSO, id);
        return detalhar(obter(id));
    }

    private static boolean veRascunhos(UsuarioAutenticado ator) {
        return ator.perfis().contains(Perfil.ADMINISTRADOR);
    }

    private Modelo obter(UUID id) {
        return modelos.buscar(id).orElseThrow(RecursoNaoEncontradoException::new);
    }

    private Modelo obterRascunho(UUID id, long versao) {
        modelos.bloquear(id);
        var m = obter(id);
        if (m.publicado()) {
            throw new ApiException(CodigoErro.MODELO_PUBLICADO);
        }
        if (m.versao() != versao) {
            throw new ApiException(CodigoErro.CONFLITO_DE_VERSAO);
        }
        return m;
    }

    private void exigirIdentificadorLivre(String identificador, UUID exceto) {
        if (modelos.identificadorEmUso(identificador, exceto)) {
            throw new ApiException(CodigoErro.IDENTIFICADOR_EM_USO);
        }
    }

    /** O banco não guarda referência a nó inexistente. O restante só é exigido ao publicar. */
    private static void exigirReferenciasExistentes(TabelaDecisao arvore) {
        var codigos = new HashSet<String>();
        for (int i = 0; i < arvore.criterios().size(); i++) {
            if (!codigos.add(arvore.criterios().get(i).codigo())) {
                throw new DadosInvalidosException("arvore.criterios[%d].codigo".formatted(i), "está repetido");
            }
        }
        if (arvore.inicial() != null && !codigos.contains(arvore.inicial())) {
            throw new DadosInvalidosException("arvore.inicial", "deve ser um critério deste modelo");
        }
        for (int i = 0; i < arvore.criterios().size(); i++) {
            LinhaCriterio linha = arvore.criterios().get(i);
            exigirDestino(codigos, linha.sim(), "arvore.criterios[%d].sim".formatted(i));
            exigirDestino(codigos, linha.nao(), "arvore.criterios[%d].nao".formatted(i));
        }
    }

    private static void exigirDestino(HashSet<String> codigos, String destino, String campo) {
        if (destino != null && !codigos.contains(destino) && Estrategia.deCodigo(destino).isEmpty()) {
            throw new DadosInvalidosException(campo, "deve ser um critério deste modelo ou uma estratégia");
        }
    }

    private ModeloDetalhe detalhar(Modelo m) {
        return new ModeloDetalhe(
                m.id(), m.identificador(), m.descricao(), m.global(), m.base(), m.status(), m.publicadoEm(),
                m.criadoEm(), m.atualizadoEm(), m.versao(), TabelaDecisao.de(modelos.carregarGrafo(m.id())));
    }
}
