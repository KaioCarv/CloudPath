package br.unirio.cloudpath.inventory.application;

import static br.unirio.cloudpath.inventory.application.Apoio.RECURSO;
import static br.unirio.cloudpath.inventory.application.Apoio.conferirVersao;
import static br.unirio.cloudpath.inventory.application.Apoio.opcional;
import static br.unirio.cloudpath.inventory.application.Apoio.ou;

import br.unirio.cloudpath.audit.AcaoAuditada;
import br.unirio.cloudpath.audit.RegistroAuditoria;
import br.unirio.cloudpath.inventory.domain.Criticidade;
import br.unirio.cloudpath.inventory.domain.DadosDependencia;
import br.unirio.cloudpath.inventory.domain.Dependencia;
import br.unirio.cloudpath.inventory.domain.Sistema;
import br.unirio.cloudpath.inventory.infrastructure.DependenciaRepository;
import br.unirio.cloudpath.inventory.infrastructure.SistemaRepository;
import br.unirio.cloudpath.shared.seguranca.UsuarioAutenticado;
import br.unirio.cloudpath.shared.tenant.ContextoOrganizacao;
import br.unirio.cloudpath.shared.web.DadosInvalidosException;
import br.unirio.cloudpath.shared.web.RecursoNaoEncontradoException;
import java.time.Clock;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Dependências entre sistemas ou com serviços externos (RF04, RN09). */
@Service
public class DependenciaService {

    public enum Sentido {
        /** O que o sistema usa. */
        SAIDA,
        /** Quem usa o sistema. */
        ENTRADA
    }

    public record Referencia(UUID id, String nome) {}

    /** Destino nulo indica dependência externa, identificada por {@code nomeExterno}. */
    public record DependenciaResumo(
            UUID id, Referencia origem, Referencia destino, String nomeExterno, String tipo,
            Criticidade criticidade, String descricao, long versao) {}

    /** Na alteração, campo nulo mantém o valor, e destino e nome externo substituem um ao outro. */
    public record Pedido(
            UUID destinoId, String nomeExterno, String tipo, Criticidade criticidade, String descricao) {}

    private final SistemaRepository sistemas;
    private final DependenciaRepository dependencias;
    private final RegistroAuditoria auditoria;
    private final Clock relogio;

    DependenciaService(
            SistemaRepository sistemas,
            DependenciaRepository dependencias,
            RegistroAuditoria auditoria,
            Clock relogio) {
        this.sistemas = sistemas;
        this.dependencias = dependencias;
        this.auditoria = auditoria;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public Page<DependenciaResumo> listar(UUID sistemaId, Sentido sentido, int pagina, int tamanho) {
        sistemas.buscar(sistemaId).orElseThrow(RecursoNaoEncontradoException::new);
        var pedido = PageRequest.of(pagina, tamanho, Sort.by("criadoEm", "id"));
        var itens = sentido == Sentido.SAIDA
                ? dependencias.findByOrigemId(sistemaId, pedido)
                : dependencias.findByDestinoIdAndOrigemExcluidoEmIsNull(sistemaId, pedido);
        return itens.map(DependenciaService::resumir);
    }

    @Transactional
    public DependenciaResumo adicionar(UUID origemId, Pedido p, UsuarioAutenticado ator) {
        var origem = vincular(origemId);
        String externo = opcional(p.nomeExterno());
        exigirUmDestino(p.destinoId(), externo);
        var dados = new DadosDependencia(
                destino(origemId, p.destinoId()), externo, p.tipo().strip(), p.criticidade(), p.descricao().strip());
        var d = new Dependencia(ContextoOrganizacao.obrigatoria(), origem, dados, relogio.instant());
        dependencias.saveAndFlush(d);
        auditoria.registrar(AcaoAuditada.DEPENDENCIA_ADICIONADA, ator.id(), RECURSO, origemId);
        return resumir(d);
    }

    @Transactional
    public DependenciaResumo alterar(UUID origemId, UUID id, long versao, Pedido p, UsuarioAutenticado ator) {
        var d = obter(origemId, id, versao);
        var atual = d.getDados();
        Sistema destino = atual.destino();
        String externo = atual.nomeExterno();
        if (p.destinoId() != null || p.nomeExterno() != null) {
            externo = opcional(p.nomeExterno());
            exigirUmDestino(p.destinoId(), externo);
            destino = destino(origemId, p.destinoId());
        }
        var novo = new DadosDependencia(
                destino, externo, ou(p.tipo(), atual.tipo()).strip(), ou(p.criticidade(), atual.criticidade()),
                ou(p.descricao(), atual.descricao()).strip());
        if (!novo.equals(atual)) {
            d.alterar(novo, relogio.instant());
            dependencias.saveAndFlush(d);
            auditoria.registrar(AcaoAuditada.DEPENDENCIA_ALTERADA, ator.id(), RECURSO, origemId);
        }
        return resumir(d);
    }

    @Transactional
    public void remover(UUID origemId, UUID id, long versao, UsuarioAutenticado ator) {
        dependencias.delete(obter(origemId, id, versao));
        auditoria.registrar(AcaoAuditada.DEPENDENCIA_REMOVIDA, ator.id(), RECURSO, origemId);
    }

    private static void exigirUmDestino(UUID destinoId, String externo) {
        if ((destinoId == null) == (externo == null)) {
            throw new DadosInvalidosException(
                    "destinoId", "informe um sistema do inventário ou um nome externo, e não ambos");
        }
    }

    /** Destino inexistente, excluído ou de outra organização: 404, sem distinguir os casos (T15). */
    private Sistema destino(UUID origemId, UUID destinoId) {
        if (destinoId == null) {
            return null;
        }
        if (destinoId.equals(origemId)) {
            throw new DadosInvalidosException("destinoId", "deve ser diferente do sistema de origem");
        }
        return vincular(destinoId);
    }

    private Sistema vincular(UUID sistemaId) {
        return sistemas.buscarParaVincular(sistemaId).orElseThrow(RecursoNaoEncontradoException::new);
    }

    private Dependencia obter(UUID origemId, UUID id, long versao) {
        vincular(origemId);
        var d = dependencias.findByIdAndOrigemId(id, origemId).orElseThrow(RecursoNaoEncontradoException::new);
        conferirVersao(d.getVersao(), versao);
        return d;
    }

    private static DependenciaResumo resumir(Dependencia d) {
        var dados = d.getDados();
        return new DependenciaResumo(
                d.getId(), referir(d.getOrigem()), dados.destino() == null ? null : referir(dados.destino()),
                dados.nomeExterno(), dados.tipo(), dados.criticidade(), dados.descricao(), d.getVersao());
    }

    private static Referencia referir(Sistema s) {
        return new Referencia(s.getId(), s.getNome());
    }
}
