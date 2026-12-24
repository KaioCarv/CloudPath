package br.unirio.cloudpath.review.infrastructure;

import br.unirio.cloudpath.decisionmodel.domain.Estrategia;
import br.unirio.cloudpath.review.domain.DecisaoGestor;
import br.unirio.cloudpath.review.domain.PreRequisitoRegistrado;
import br.unirio.cloudpath.review.domain.Responsavel;
import br.unirio.cloudpath.review.domain.RevisaoGerencial;
import br.unirio.cloudpath.review.domain.TipoPreRequisito;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Revisões e pré-requisitos, só de inserção. O escopo é aplicado pelo banco (ADR 0003). */
@Repository
public class RevisaoRepository {

    private final JdbcClient jdbc;

    RevisaoRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Da mais recente à mais antiga. */
    public List<RevisaoGerencial> revisoes(UUID avaliacao) {
        return jdbc.sql("""
                select v.numero, v.decisao, v.estrategia_alternativa, v.motivo, v.revisada_em,
                       u.id as pessoa_id, u.nome as pessoa_nome
                  from revisao v
                  join recomendacao r on r.id = v.recomendacao_id
                  join usuario u on u.organizacao_id = v.organizacao_id and u.id = v.gestor_id
                 where r.avaliacao_id = ?
                 order by v.numero desc
                """).param(avaliacao)
                .query((rs, i) -> {
                    String alternativa = rs.getString("estrategia_alternativa");
                    return new RevisaoGerencial(
                            rs.getInt("numero"), DecisaoGestor.valueOf(rs.getString("decisao")),
                            alternativa == null ? null : Estrategia.valueOf(alternativa), rs.getString("motivo"),
                            pessoa(rs), instante(rs, "revisada_em"));
                })
                .list();
    }

    /** Todos os registros, do mais recente ao mais antigo. */
    public List<PreRequisitoRegistrado> preRequisitos(UUID avaliacao) {
        return jdbc.sql("""
                select p.tipo, p.descricao, p.evidencia, p.registrado_em, u.id as pessoa_id, u.nome as pessoa_nome
                  from pre_requisito_aprovacao p
                  join usuario u on u.organizacao_id = p.organizacao_id and u.id = p.responsavel_id
                 where p.avaliacao_id = ?
                 order by p.registrado_em desc, p.id desc
                """).param(avaliacao)
                .query((rs, i) -> new PreRequisitoRegistrado(
                        TipoPreRequisito.valueOf(rs.getString("tipo")), rs.getString("descricao"),
                        rs.getString("evidencia"), pessoa(rs), instante(rs, "registrado_em")))
                .list();
    }

    /** Falha por chave duplicada se outra revisão com o mesmo número já tiver sido gravada. */
    public void revisar(
            UUID avaliacao, int numero, UUID gestor, DecisaoGestor decisao, Estrategia alternativa, String motivo,
            Instant agora) {
        jdbc.sql("""
                insert into revisao (organizacao_id, recomendacao_id, numero, gestor_id, decisao,
                                     estrategia_alternativa, motivo, revisada_em)
                select organizacao_id, id, ?, ?, ?, ?, ?, ? from recomendacao where avaliacao_id = ?
                """)
                .params(numero, gestor, decisao.name(), alternativa == null ? null : alternativa.name(), motivo,
                        Timestamp.from(agora), avaliacao)
                .update();
    }

    public void registrar(
            UUID avaliacao, TipoPreRequisito tipo, String descricao, String evidencia, UUID responsavel,
            Instant agora) {
        jdbc.sql("""
                insert into pre_requisito_aprovacao (organizacao_id, avaliacao_id, tipo, descricao, evidencia,
                                                     responsavel_id, registrado_em)
                select organizacao_id, id, ?, ?, ?, ?, ? from avaliacao where id = ?
                """)
                .params(tipo.name(), descricao, evidencia, responsavel, Timestamp.from(agora), avaliacao)
                .update();
    }

    private static Responsavel pessoa(ResultSet rs) throws SQLException {
        return new Responsavel(rs.getObject("pessoa_id", UUID.class), rs.getString("pessoa_nome"));
    }

    private static Instant instante(ResultSet rs, String coluna) throws SQLException {
        return rs.getObject(coluna, OffsetDateTime.class).toInstant();
    }
}
