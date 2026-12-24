package br.unirio.cloudpath.retention.infrastructure;

import br.unirio.cloudpath.shared.tenant.ContextoOrganizacao;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Apaga somente por meio das funções da migration V7. Exceto {@link #organizacoes()}, exige organização definida. */
@Repository
public class RetencaoRepository {

    /** Prazos aplicados, em dias. */
    public record Prazos(int auditoria, int sessao, int sistema) {}

    private final JdbcClient jdbc;

    RetencaoRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<UUID> organizacoes() {
        return jdbc.sql("select retencao_organizacoes()").query(UUID.class).list();
    }

    /** Falso se outra instância já está limpando a mesma organização. A trava termina com a transação. */
    public boolean reservar() {
        return jdbc.sql("select pg_try_advisory_xact_lock(hashtextextended('retencao:' || organizacao_atual(), 0))")
                .query(Boolean.class).single();
    }

    public boolean concluidaEm(LocalDate dia) {
        return jdbc.sql("select exists (select 1 from execucao_retencao where dia = ? and situacao = 'CONCLUIDA')")
                .param(dia).query(Boolean.class).single();
    }

    public int expurgarAuditoria(Instant antes) {
        return jdbc.sql("select expurgar_auditoria(?)").param(Timestamp.from(antes)).query(Integer.class).single();
    }

    public int expurgarSessoes(Instant antes) {
        return jdbc.sql("select expurgar_sessoes(?)").param(Timestamp.from(antes)).query(Integer.class).single();
    }

    public List<UUID> expurgarSistemas(Instant antes) {
        return jdbc.sql("select expurgar_sistemas(?)").param(Timestamp.from(antes)).query(UUID.class).list();
    }

    public void registrarConclusao(
            LocalDate dia, Instant agora, Prazos prazos, int auditorias, int sessoes, int sistemas) {
        inserir(dia, "CONCLUIDA", agora, prazos, auditorias, sessoes, sistemas);
    }

    /** Só a primeira falha do dia é gravada; as demais ficam no log. */
    public void registrarFalha(LocalDate dia, Instant agora, Prazos prazos) {
        inserir(dia, "FALHA", agora, prazos, null, null, null);
    }

    private void inserir(LocalDate dia, String situacao, Instant agora, Prazos prazos, Integer auditorias,
            Integer sessoes, Integer sistemas) {
        jdbc.sql("""
                insert into execucao_retencao
                    (organizacao_id, dia, situacao, executada_em, auditoria_dias, sessao_dias, sistema_dias,
                     auditorias_removidas, sessoes_removidas, sistemas_removidos)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                on conflict on constraint execucao_retencao_dia_uk do nothing
                """)
                .params(Arrays.asList(ContextoOrganizacao.obrigatoria(), dia, situacao, Timestamp.from(agora),
                        prazos.auditoria(), prazos.sessao(), prazos.sistema(), auditorias, sessoes, sistemas))
                .update();
    }
}
