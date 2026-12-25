package br.unirio.cloudpath.retention.application;

import br.unirio.cloudpath.audit.AcaoAuditada;
import br.unirio.cloudpath.audit.RegistroAuditoria;
import br.unirio.cloudpath.retention.infrastructure.RetencaoRepository;
import br.unirio.cloudpath.retention.infrastructure.RetencaoRepository.Prazos;
import br.unirio.cloudpath.retention.infrastructure.RetencaoRepository.Removidos;
import br.unirio.cloudpath.shared.tenant.ContextoOrganizacao;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Limpeza diária por prazo de retenção (D10 e D15, ADR 0010). Cada organização tem a própria transação: a falha de uma não
 * desfaz nem impede a limpeza das outras.
 */
@Service
public class RetencaoService {

    private static final Logger LOG = LoggerFactory.getLogger(RetencaoService.class);

    private final RetencaoRepository retencao;
    private final RegistroAuditoria auditoria;
    private final RetencaoProperties config;
    private final TransactionTemplate transacao;
    private final Clock relogio;

    RetencaoService(RetencaoRepository retencao, RegistroAuditoria auditoria, RetencaoProperties config,
            TransactionTemplate transacao, Clock relogio) {
        this.retencao = retencao;
        this.auditoria = auditoria;
        this.config = config;
        this.transacao = transacao;
        this.relogio = relogio;
    }

    /** Pode ser chamada quantas vezes for preciso: limpa cada organização uma vez por dia, a partir do horário. */
    public void executar() {
        Instant agora = relogio.instant();
        var local = agora.atZone(config.fuso());
        if (local.toLocalTime().isBefore(config.horario())) {
            return;
        }
        LocalDate dia = local.toLocalDate();
        for (UUID organizacao : retencao.organizacoes()) {
            try {
                naOrganizacao(organizacao, () -> limpar(organizacao, dia, agora));
            } catch (RuntimeException e) {
                LOG.error("Falha na limpeza da organização {}", organizacao, e);
                registrarFalha(organizacao, dia, agora);
            }
        }
    }

    private void limpar(UUID organizacao, LocalDate dia, Instant agora) {
        if (!retencao.reservar() || retencao.concluidaEm(dia)) {
            return;
        }
        var sistemas = retencao.expurgarSistemas(antes(agora, config.sistemaExcluidoDias()));
        sistemas.forEach(id -> auditoria.registrar(AcaoAuditada.SISTEMA_EXPURGADO, null, "SISTEMA", id));
        int sessoes = retencao.expurgarSessoes(antes(agora, config.sessaoDias()));
        int links = retencao.expurgarLinksSenha(antes(agora, config.linkSenhaDias()));
        int auditorias = retencao.expurgarAuditoria(antes(agora, config.auditoriaDias()));
        retencao.registrarConclusao(dia, agora, prazos(), new Removidos(auditorias, sessoes, sistemas.size(), links));
        LOG.info("Limpeza da organização {}: {} registros de auditoria, {} sessões, {} sistemas e {} links de senha",
                organizacao, auditorias, sessoes, sistemas.size(), links);
    }

    private void registrarFalha(UUID organizacao, LocalDate dia, Instant agora) {
        try {
            naOrganizacao(organizacao, () -> retencao.registrarFalha(dia, agora, prazos()));
        } catch (RuntimeException e) {
            LOG.error("A falha da organização {} não pôde ser registrada no banco", organizacao, e);
        }
    }

    private void naOrganizacao(UUID organizacao, Runnable acao) {
        ContextoOrganizacao.executarComo(organizacao, () -> {
            transacao.executeWithoutResult(s -> acao.run());
            return null;
        });
    }

    private Prazos prazos() {
        return new Prazos(config.auditoriaDias(), config.sessaoDias(), config.sistemaExcluidoDias(),
                config.linkSenhaDias());
    }

    private static Instant antes(Instant agora, int dias) {
        return agora.minus(dias, ChronoUnit.DAYS);
    }
}
