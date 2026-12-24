package br.unirio.cloudpath.inventory.application;

import static br.unirio.cloudpath.inventory.application.Apoio.RECURSO;
import static br.unirio.cloudpath.inventory.application.Apoio.conferirVersao;
import static br.unirio.cloudpath.inventory.application.Apoio.opcional;
import static br.unirio.cloudpath.inventory.application.Apoio.ou;

import br.unirio.cloudpath.audit.AcaoAuditada;
import br.unirio.cloudpath.audit.RegistroAuditoria;
import br.unirio.cloudpath.inventory.domain.DadosTecnologia;
import br.unirio.cloudpath.inventory.domain.Tecnologia;
import br.unirio.cloudpath.inventory.infrastructure.SistemaRepository;
import br.unirio.cloudpath.inventory.infrastructure.TecnologiaRepository;
import br.unirio.cloudpath.shared.seguranca.UsuarioAutenticado;
import br.unirio.cloudpath.shared.tenant.ContextoOrganizacao;
import br.unirio.cloudpath.shared.web.RecursoNaoEncontradoException;
import java.time.Clock;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Sort.Order;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Tecnologias de um sistema (RF03). Só são alcançadas pelo sistema a que pertencem. */
@Service
public class TecnologiaService {

    public record TecnologiaResumo(
            UUID id, String tipo, String nome, String versaoTecnologia, String evidencia, long versao) {}

    private final SistemaRepository sistemas;
    private final TecnologiaRepository tecnologias;
    private final RegistroAuditoria auditoria;
    private final Clock relogio;

    TecnologiaService(
            SistemaRepository sistemas,
            TecnologiaRepository tecnologias,
            RegistroAuditoria auditoria,
            Clock relogio) {
        this.sistemas = sistemas;
        this.tecnologias = tecnologias;
        this.auditoria = auditoria;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public Page<TecnologiaResumo> listar(UUID sistemaId, int pagina, int tamanho) {
        sistemas.buscar(sistemaId).orElseThrow(RecursoNaoEncontradoException::new);
        // O tipo é texto livre: "Linguagem" e "linguagem" ficam juntos.
        var ordem = Sort.by(Order.by("tipo").ignoreCase(), Order.by("nome").ignoreCase(), Order.by("id"));
        return tecnologias.findBySistemaId(sistemaId, PageRequest.of(pagina, tamanho, ordem))
                .map(TecnologiaService::resumir);
    }

    @Transactional
    public TecnologiaResumo adicionar(UUID sistemaId, DadosTecnologia d, UsuarioAutenticado ator) {
        vincular(sistemaId);
        var dados = new DadosTecnologia(
                d.tipo().strip(), d.nome().strip(), opcional(d.versaoTecnologia()), opcional(d.evidencia()));
        var t = new Tecnologia(ContextoOrganizacao.obrigatoria(), sistemaId, dados, relogio.instant());
        tecnologias.saveAndFlush(t);
        auditoria.registrar(AcaoAuditada.TECNOLOGIA_ADICIONADA, ator.id(), RECURSO, sistemaId);
        return resumir(t);
    }

    /** Campo nulo mantém o valor; versão ou evidência em branco apaga. */
    @Transactional
    public TecnologiaResumo alterar(
            UUID sistemaId, UUID id, long versao, DadosTecnologia pedido, UsuarioAutenticado ator) {
        var t = obter(sistemaId, id, versao);
        var atual = t.getDados();
        var novo = new DadosTecnologia(
                ou(pedido.tipo(), atual.tipo()).strip(),
                ou(pedido.nome(), atual.nome()).strip(),
                opcional(pedido.versaoTecnologia(), atual.versaoTecnologia()),
                opcional(pedido.evidencia(), atual.evidencia()));
        if (!novo.equals(atual)) {
            t.alterar(novo, relogio.instant());
            tecnologias.saveAndFlush(t);
            auditoria.registrar(AcaoAuditada.TECNOLOGIA_ALTERADA, ator.id(), RECURSO, sistemaId);
        }
        return resumir(t);
    }

    @Transactional
    public void remover(UUID sistemaId, UUID id, long versao, UsuarioAutenticado ator) {
        tecnologias.delete(obter(sistemaId, id, versao));
        auditoria.registrar(AcaoAuditada.TECNOLOGIA_REMOVIDA, ator.id(), RECURSO, sistemaId);
    }

    private void vincular(UUID sistemaId) {
        sistemas.buscarParaVincular(sistemaId).orElseThrow(RecursoNaoEncontradoException::new);
    }

    private Tecnologia obter(UUID sistemaId, UUID id, long versao) {
        vincular(sistemaId);
        var t = tecnologias.findByIdAndSistemaId(id, sistemaId).orElseThrow(RecursoNaoEncontradoException::new);
        conferirVersao(t.getVersao(), versao);
        return t;
    }

    private static TecnologiaResumo resumir(Tecnologia t) {
        var d = t.getDados();
        return new TecnologiaResumo(
                t.getId(), d.tipo(), d.nome(), d.versaoTecnologia(), d.evidencia(), t.getVersao());
    }
}
