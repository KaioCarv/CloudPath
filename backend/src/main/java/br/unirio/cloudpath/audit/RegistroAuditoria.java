package br.unirio.cloudpath.audit;

import br.unirio.cloudpath.shared.tenant.ContextoOrganizacao;
import br.unirio.cloudpath.shared.web.CorrelacaoFilter;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Trilha somente de inserção (RNF10). Aceita apenas identificadores, nunca texto livre. */
@Component
public class RegistroAuditoria {

    private final JdbcClient jdbc;
    private final Clock relogio;

    RegistroAuditoria(JdbcClient jdbc, Clock relogio) {
        this.jdbc = jdbc;
        this.relogio = relogio;
    }

    /** Participa da transação da operação auditada, que deve ter organização definida. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(AcaoAuditada acao, UUID atorId, String recursoTipo, UUID recursoId) {
        UUID organizacao = ContextoOrganizacao.atual()
                .orElseThrow(() -> new IllegalStateException("Auditoria sem organização"));
        jdbc.sql("""
                insert into auditoria
                    (id, organizacao_id, ator_id, acao, recurso_tipo, recurso_id, correlacao_id, ocorrida_em)
                values (?, ?, ?, ?, ?, ?, ?, ?)
                """)
                .params(UUID.randomUUID(), organizacao, atorId, acao.name(), recursoTipo, recursoId,
                        CorrelacaoFilter.atual(), Timestamp.from(relogio.instant()))
                .update();
    }
}
