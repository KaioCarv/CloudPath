package br.unirio.cloudpath.decisionmodel.infrastructure;

import br.unirio.cloudpath.decisionmodel.domain.Estrategia;
import br.unirio.cloudpath.decisionmodel.domain.GrafoDecisao;
import br.unirio.cloudpath.decisionmodel.domain.Modelo;
import br.unirio.cloudpath.decisionmodel.domain.Modelo.ModeloBase;
import br.unirio.cloudpath.decisionmodel.domain.No;
import br.unirio.cloudpath.decisionmodel.domain.No.Criterio;
import br.unirio.cloudpath.decisionmodel.domain.No.Folha;
import br.unirio.cloudpath.decisionmodel.domain.Resposta;
import br.unirio.cloudpath.decisionmodel.domain.StatusModelo;
import br.unirio.cloudpath.decisionmodel.domain.Transicao;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Modelos visíveis à organização: os próprios e o global. O escopo é aplicado pelo banco (ADRs 0003 e 0006).
 * Usa SQL porque nós e transições são lidos e gravados sempre em conjunto.
 */
@Repository
public class ModeloRepository {

    private static final String SELECAO = """
            select m.id, m.identificador, m.descricao, m.organizacao_id is null as global, m.modelo_base_id,
                   b.identificador as base_identificador, m.status, m.publicado_em, m.criado_em, m.atualizado_em,
                   m.versao
              from modelo_decisao m left join modelo_decisao b on b.id = m.modelo_base_id
            """;

    private final JdbcClient jdbc;

    ModeloRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Status nulo não restringe. */
    public List<Modelo> listar(StatusModelo status, long inicio, int limite) {
        return jdbc.sql(SELECAO + """
                 where :status::varchar is null or m.status = :status
                 order by m.criado_em desc, m.id limit :limite offset :inicio
                """)
                .param("status", nome(status)).param("limite", limite).param("inicio", inicio)
                .query(ModeloRepository::ler).list();
    }

    public long contar(StatusModelo status) {
        return jdbc.sql("select count(*) from modelo_decisao where :status::varchar is null or status = :status")
                .param("status", nome(status)).query(Long.class).single();
    }

    public Optional<Modelo> buscar(UUID id) {
        return jdbc.sql(SELECAO + " where m.id = ?").param(id).query(ModeloRepository::ler).optional();
    }

    /** Impede outra edição ou publicação até o fim da transação. Não alcança o modelo global, que não é editável. */
    public void bloquear(UUID id) {
        jdbc.sql("select id from modelo_decisao where id = ? for update").param(id).query(UUID.class).optional();
    }

    public boolean identificadorEmUso(String identificador, UUID exceto) {
        return jdbc.sql("""
                select exists (select 1 from modelo_decisao
                                where lower(identificador) = lower(?) and id is distinct from ?::uuid)
                """).param(identificador).param(exceto).query(Boolean.class).single();
    }

    public void inserir(UUID id, UUID organizacao, String identificador, String descricao, UUID base, Instant agora) {
        jdbc.sql("""
                insert into modelo_decisao
                    (id, organizacao_id, identificador, descricao, modelo_base_id, criado_em, atualizado_em)
                values (?, ?, ?, ?, ?, ?, ?)
                """)
                .params(id, organizacao, identificador, descricao, base, Timestamp.from(agora), Timestamp.from(agora))
                .update();
    }

    public void alterar(UUID id, String identificador, String descricao, Instant agora) {
        jdbc.sql("""
                update modelo_decisao
                   set identificador = ?, descricao = ?, atualizado_em = ?, versao = versao + 1
                 where id = ?
                """).params(identificador, descricao, Timestamp.from(agora), id).update();
    }

    public void publicar(UUID id, Instant agora) {
        jdbc.sql("""
                update modelo_decisao
                   set status = 'PUBLICADO', publicado_em = ?, atualizado_em = ?, versao = versao + 1
                 where id = ?
                """).params(Timestamp.from(agora), Timestamp.from(agora), id).update();
    }

    public GrafoDecisao carregarGrafo(UUID modeloId) {
        String inicial = jdbc.sql("""
                select n.codigo from modelo_decisao m join no_decisao n on n.id = m.no_inicial_id where m.id = ?
                """).param(modeloId).query(String.class).optional().orElse(null);
        // DC2 antes de DC10; estratégias em ordem alfabética.
        List<No> nos = jdbc.sql("""
                select codigo, dimensao, pergunta, estrategia from no_decisao where modelo_id = ?
                 order by tipo, length(codigo) * (tipo = 'CRITERIO')::int, codigo
                """).param(modeloId).query((rs, i) -> lerNo(rs)).list();
        List<Transicao> transicoes = jdbc.sql("""
                select o.codigo as origem, t.resposta, d.codigo as destino
                  from transicao t
                  join no_decisao o on o.id = t.origem_no_id
                  join no_decisao d on d.id = t.destino_no_id
                 where t.modelo_id = ? order by o.codigo, t.resposta
                """).param(modeloId)
                .query((rs, i) -> new Transicao(
                        rs.getString("origem"), Resposta.valueOf(rs.getString("resposta")), rs.getString("destino")))
                .list();
        return new GrafoDecisao(inicial, nos, transicoes);
    }

    /** Substitui todo o conteúdo do rascunho. Inicial e destinos devem existir no grafo. */
    public void substituirGrafo(UUID modeloId, GrafoDecisao grafo) {
        jdbc.sql("update modelo_decisao set no_inicial_id = null where id = ?").param(modeloId).update();
        jdbc.sql("delete from transicao where modelo_id = ?").param(modeloId).update();
        jdbc.sql("delete from no_decisao where modelo_id = ?").param(modeloId).update();
        Map<String, UUID> ids = new HashMap<>();
        for (No no : grafo.nos()) {
            UUID id = UUID.randomUUID();
            ids.put(no.codigo(), id);
            var comando = jdbc.sql("""
                    insert into no_decisao (id, modelo_id, tipo, codigo, dimensao, pergunta, estrategia)
                    values (?, ?, ?, ?, ?, ?, ?)
                    """);
            switch (no) {
                case Criterio c ->
                    comando.params(id, modeloId, "CRITERIO", c.codigo(), c.dimensao(), c.pergunta(), null).update();
                case Folha f ->
                    comando.params(id, modeloId, "ESTRATEGIA", f.codigo(), null, null, f.codigo()).update();
            }
        }
        for (Transicao t : grafo.transicoes()) {
            jdbc.sql("""
                    insert into transicao (id, modelo_id, origem_no_id, resposta, destino_no_id) values (?, ?, ?, ?, ?)
                    """)
                    .params(UUID.randomUUID(), modeloId, ids.get(t.origem()), t.resposta().name(), ids.get(t.destino()))
                    .update();
        }
        if (grafo.inicial() != null) {
            jdbc.sql("update modelo_decisao set no_inicial_id = ? where id = ?")
                    .params(ids.get(grafo.inicial()), modeloId).update();
        }
    }

    private static String nome(StatusModelo status) {
        return status == null ? null : status.name();
    }

    private static No lerNo(ResultSet rs) throws SQLException {
        String estrategia = rs.getString("estrategia");
        return estrategia == null
                ? new Criterio(rs.getString("codigo"), rs.getString("dimensao"), rs.getString("pergunta"))
                : new Folha(Estrategia.valueOf(estrategia));
    }

    private static Modelo ler(ResultSet rs, int linha) throws SQLException {
        UUID base = rs.getObject("modelo_base_id", UUID.class);
        return new Modelo(
                rs.getObject("id", UUID.class), rs.getString("identificador"), rs.getString("descricao"),
                rs.getBoolean("global"), base == null ? null : new ModeloBase(base, rs.getString("base_identificador")),
                StatusModelo.valueOf(rs.getString("status")), instante(rs, "publicado_em"), instante(rs, "criado_em"),
                instante(rs, "atualizado_em"), rs.getLong("versao"));
    }

    private static Instant instante(ResultSet rs, String coluna) throws SQLException {
        var valor = rs.getObject(coluna, OffsetDateTime.class);
        return valor == null ? null : valor.toInstant();
    }
}
