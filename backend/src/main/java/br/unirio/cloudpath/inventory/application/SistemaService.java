package br.unirio.cloudpath.inventory.application;

import static br.unirio.cloudpath.inventory.application.Apoio.RECURSO;
import static br.unirio.cloudpath.inventory.application.Apoio.conferirVersao;
import static br.unirio.cloudpath.inventory.application.Apoio.opcional;
import static br.unirio.cloudpath.inventory.application.Apoio.ou;

import br.unirio.cloudpath.audit.AcaoAuditada;
import br.unirio.cloudpath.audit.RegistroAuditoria;
import br.unirio.cloudpath.inventory.application.DependenciaService.Referencia;
import br.unirio.cloudpath.inventory.domain.Ambiente;
import br.unirio.cloudpath.inventory.domain.Criticidade;
import br.unirio.cloudpath.inventory.domain.DadosSistema;
import br.unirio.cloudpath.inventory.domain.FiltroSistemas;
import br.unirio.cloudpath.inventory.domain.Sistema;
import br.unirio.cloudpath.inventory.domain.SituacaoAvaliacao;
import br.unirio.cloudpath.inventory.infrastructure.SistemaRepository;
import br.unirio.cloudpath.shared.seguranca.UsuarioAutenticado;
import br.unirio.cloudpath.shared.tenant.ContextoOrganizacao;
import br.unirio.cloudpath.shared.web.RecursoNaoEncontradoException;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Inventário de sistemas da organização (RF02 e RF05). O escopo é aplicado pelo banco (ADR 0003). */
@Service
public class SistemaService {

    public record SistemaResumo(
            UUID id, String nome, Ambiente ambiente, Criticidade criticidade, SituacaoAvaliacao situacao) {}

    public record SistemaDetalhe(
            UUID id, String nome, String descricao, String arquitetura, Ambiente ambiente, Criticidade criticidade,
            SituacaoAvaliacao situacao, Instant criadoEm, Instant atualizadoEm, long versao) {}

    private final SistemaRepository sistemas;
    private final RegistroAuditoria auditoria;
    private final Clock relogio;

    SistemaService(
            SistemaRepository sistemas,
            RegistroAuditoria auditoria,
            Clock relogio) {
        this.sistemas = sistemas;
        this.auditoria = auditoria;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public Page<SistemaResumo> listar(FiltroSistemas filtro, int pagina, int tamanho) {
        String nome = filtro.nome() == null ? "" : filtro.nome().strip();
        return sistemas.filtrar(
                        new FiltroSistemas(nome, filtro.ambiente(), filtro.criticidade(), filtro.situacao()),
                        PageRequest.of(pagina, tamanho, Sort.by("nomeBusca", "id")))
                .map(SistemaService::resumir);
    }

    @Transactional(readOnly = true)
    public SistemaDetalhe buscar(UUID id) {
        return detalhar(obter(id));
    }

    @Transactional
    public SistemaDetalhe criar(DadosSistema dados, UsuarioAutenticado ator) {
        var s = new Sistema(ContextoOrganizacao.obrigatoria(), normalizar(dados), relogio.instant());
        sistemas.saveAndFlush(s);
        auditoria.registrar(AcaoAuditada.SISTEMA_CRIADO, ator.id(), RECURSO, s.getId());
        return detalhar(s);
    }

    /** Campo nulo mantém o valor; arquitetura em branco apaga. */
    @Transactional
    public SistemaDetalhe alterar(UUID id, long versao, DadosSistema pedido, UsuarioAutenticado ator) {
        var s = obter(id);
        conferirVersao(s.getVersao(), versao);
        var atual = s.getDados();
        var novo = new DadosSistema(
                ou(pedido.nome(), atual.nome()).strip(),
                ou(pedido.descricao(), atual.descricao()).strip(),
                opcional(pedido.arquitetura(), atual.arquitetura()),
                ou(pedido.ambiente(), atual.ambiente()),
                ou(pedido.criticidade(), atual.criticidade()));
        if (!novo.equals(atual)) {
            s.alterar(novo, relogio.instant());
            sistemas.saveAndFlush(s);
            auditoria.registrar(AcaoAuditada.SISTEMA_ALTERADO, ator.id(), RECURSO, id);
        }
        return detalhar(s);
    }

    /**
     * Exclusão lógica, recusada enquanto outro sistema depender deste. As dependências de que ele é a origem
     * não são apagadas: ficam ocultas junto com ele.
     */
    @Transactional
    public void excluir(UUID id, long versao, UsuarioAutenticado ator) {
        var s = sistemas.buscarParaExcluir(id).orElseThrow(RecursoNaoEncontradoException::new);
        conferirVersao(s.getVersao(), versao);
        var dependentes = sistemas.dependentes(id);
        if (!dependentes.isEmpty()) {
            throw new SistemaEmUsoException(
                    dependentes.stream().map(d -> new Referencia(d.getId(), d.getNome())).toList());
        }
        s.excluir(relogio.instant());
        auditoria.registrar(AcaoAuditada.SISTEMA_EXCLUIDO, ator.id(), RECURSO, id);
    }

    private Sistema obter(UUID id) {
        return sistemas.buscar(id).orElseThrow(RecursoNaoEncontradoException::new);
    }

    private static DadosSistema normalizar(DadosSistema d) {
        return new DadosSistema(
                d.nome().strip(), d.descricao().strip(), opcional(d.arquitetura()), d.ambiente(), d.criticidade());
    }

    private static SistemaResumo resumir(Sistema s) {
        var d = s.getDados();
        return new SistemaResumo(s.getId(), d.nome(), d.ambiente(), d.criticidade(), s.getSituacao());
    }

    private static SistemaDetalhe detalhar(Sistema s) {
        var d = s.getDados();
        return new SistemaDetalhe(
                s.getId(), d.nome(), d.descricao(), d.arquitetura(), d.ambiente(), d.criticidade(), s.getSituacao(),
                s.getCriadoEm(), s.getAtualizadoEm(), s.getVersao());
    }
}
