package br.unirio.cloudpath.assessment.infrastructure;

import br.unirio.cloudpath.assessment.domain.Avaliacao;
import br.unirio.cloudpath.assessment.domain.Avaliacao.AutorAvaliacao;
import br.unirio.cloudpath.assessment.domain.Avaliacao.SistemaAvaliado;
import br.unirio.cloudpath.assessment.domain.FiltroAvaliacoes;
import br.unirio.cloudpath.assessment.domain.Recomendacao;
import br.unirio.cloudpath.assessment.domain.RespostaRegistrada;
import br.unirio.cloudpath.assessment.domain.RestricaoConhecida;
import br.unirio.cloudpath.assessment.domain.RestricaoDeclarada;
import br.unirio.cloudpath.assessment.domain.StatusAvaliacao;
import br.unirio.cloudpath.decisionmodel.domain.Estrategia;
import br.unirio.cloudpath.decisionmodel.domain.Resposta;
import br.unirio.cloudpath.decisionmodel.domain.Resultado.Passo;
import br.unirio.cloudpath.inventory.domain.RetratoSistema;
import br.unirio.cloudpath.inventory.domain.SituacaoAvaliacao;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/**
 * Avaliações da organização. O escopo é aplicado pelo banco (ADR 0003). Os nomes de sistema, autor e modelo são
 * lidos por junção, para não consultar um a um na listagem.
 */
@Repository
public class AvaliacaoRepository {

    private static final String SELECAO = """
            select a.id, a.sistema_id, s.nome as sistema_nome, s.excluido_em is not null as sistema_excluido,
                   a.modelo_id, m.identificador, a.autor_id, u.nome as autor_nome, a.status, x.situacao,
                   a.criada_em, a.atualizada_em, a.concluida_em, a.restricao_conhecida, a.restricao_descricao, a.versao
              from avaliacao a
              join avaliacao_situacao x on x.avaliacao_id = a.id
              join sistema s on s.organizacao_id = a.organizacao_id and s.id = a.sistema_id
              join modelo_decisao m on m.id = a.modelo_id
              join usuario u on u.organizacao_id = a.organizacao_id and u.id = a.autor_id
            """;
    private static final String FILTRO = """
             where (:sistema::uuid is null or a.sistema_id = :sistema)
               and (:status::varchar is null or a.status = :status)
               and (:situacao::varchar is null or x.situacao = :situacao)
            """;

    private final JdbcClient jdbc;
    private final JsonMapper json;

    AvaliacaoRepository(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    public List<Avaliacao> listar(FiltroAvaliacoes filtro, long inicio, int limite) {
        return jdbc.sql(SELECAO + FILTRO + " order by a.criada_em desc, a.id desc limit :limite offset :inicio")
                .params(parametros(filtro)).param("limite", limite).param("inicio", inicio)
                .query(AvaliacaoRepository::ler).list();
    }

    public long contar(FiltroAvaliacoes filtro) {
        return jdbc.sql("select count(*) from avaliacao a join avaliacao_situacao x on x.avaliacao_id = a.id" + FILTRO)
                .params(parametros(filtro)).query(Long.class).single();
    }

    public Optional<Avaliacao> buscar(UUID id) {
        return jdbc.sql(SELECAO + " where a.id = ?").param(id).query(AvaliacaoRepository::ler).optional();
    }

    /** Impede outra resposta ou a conclusão até o fim da transação. */
    public Optional<Avaliacao> buscarParaAlterar(UUID id) {
        // O bloqueio vem antes, em comando próprio, para que a leitura seguinte veja o que a outra transação gravou.
        jdbc.sql("select id from avaliacao where id = ? for update").param(id).query(UUID.class).optional();
        return buscar(id);
    }

    public RetratoSistema snapshot(UUID id) {
        String texto = jdbc.sql("select snapshot_ativo::text from avaliacao where id = ?").param(id)
                .query(String.class).single();
        return json.readValue(texto, RetratoSistema.class);
    }

    public void inserir(
            UUID id, UUID organizacao, UUID sistema, UUID modelo, UUID autor, RetratoSistema snapshot, Instant agora) {
        jdbc.sql("""
                insert into avaliacao
                    (id, organizacao_id, sistema_id, modelo_id, autor_id, snapshot_ativo, criada_em, atualizada_em)
                values (?, ?, ?, ?, ?, ?::jsonb, ?, ?)
                """)
                .params(id, organizacao, sistema, modelo, autor, json.writeValueAsString(snapshot),
                        Timestamp.from(agora), Timestamp.from(agora))
                .update();
    }

    public void tocar(UUID id, Instant agora) {
        jdbc.sql("update avaliacao set atualizada_em = ?, versao = versao + 1 where id = ?")
                .params(Timestamp.from(agora), id).update();
    }

    public List<RespostaRegistrada> respostas(UUID avaliacao) {
        return jdbc.sql("""
                select n.codigo, r.valor, r.justificativa, r.evidencia, r.respondida_em, r.invalidada_em
                  from resposta r join no_decisao n on n.modelo_id = r.modelo_id and n.id = r.no_id
                 where r.avaliacao_id = ?
                """).param(avaliacao)
                .query((rs, i) -> new RespostaRegistrada(
                        rs.getString("codigo"), Resposta.valueOf(rs.getString("valor")),
                        rs.getString("justificativa"), rs.getString("evidencia"), instante(rs, "respondida_em"),
                        rs.getObject("invalidada_em") != null))
                .list();
    }

    /** Grava ou substitui a resposta, que passa a valer. */
    public void responder(
            UUID avaliacao, String criterio, Resposta valor, String justificativa, String evidencia, Instant agora) {
        jdbc.sql("""
                insert into resposta (organizacao_id, avaliacao_id, modelo_id, no_id, valor, justificativa, evidencia,
                                      respondida_em)
                select a.organizacao_id, a.id, a.modelo_id, n.id, ?, ?, ?, ?
                  from avaliacao a join no_decisao n on n.modelo_id = a.modelo_id and n.codigo = ?
                 where a.id = ?
                on conflict (avaliacao_id, no_id) do update
                   set valor = excluded.valor, justificativa = excluded.justificativa,
                       evidencia = excluded.evidencia, respondida_em = excluded.respondida_em, invalidada_em = null
                """)
                .params(valor.name(), justificativa, evidencia, Timestamp.from(agora), criterio, avaliacao)
                .update();
    }

    public void invalidar(UUID avaliacao, Collection<String> criterios, Instant agora) {
        for (String criterio : criterios) {
            jdbc.sql("""
                    update resposta r set invalidada_em = ?
                      from no_decisao n
                     where r.avaliacao_id = ? and n.modelo_id = r.modelo_id and n.id = r.no_id and n.codigo = ?
                    """).params(Timestamp.from(agora), avaliacao, criterio).update();
        }
    }

    /** A recomendação é gravada antes porque o banco a exige para concluir (V5). */
    public void concluir(UUID id, RetratoSistema snapshot, Recomendacao r, RestricaoDeclarada restricao) {
        var agora = Timestamp.from(r.criadaEm());
        jdbc.sql("""
                insert into recomendacao
                    (organizacao_id, avaliacao_id, estrategia, caminho_json, justificativa, criada_em)
                select organizacao_id, id, ?, ?::jsonb, ?, ? from avaliacao where id = ?
                """)
                .params(r.estrategia().name(), json.writeValueAsString(r.caminho()), r.justificativa(), agora, id)
                .update();
        jdbc.sql("""
                update avaliacao
                   set status = 'CONCLUIDA', snapshot_ativo = ?::jsonb, concluida_em = ?, atualizada_em = ?,
                       restricao_conhecida = ?, restricao_descricao = ?, versao = versao + 1
                 where id = ?
                """)
                .params(json.writeValueAsString(snapshot), agora, agora, restricao.conhecida().name(),
                        restricao.descricao(), id)
                .update();
    }

    public Optional<Recomendacao> recomendacao(UUID avaliacao) {
        return jdbc.sql("""
                select estrategia, caminho_json::text as caminho, justificativa, criada_em
                  from recomendacao where avaliacao_id = ?
                """).param(avaliacao)
                .query((rs, i) -> new Recomendacao(
                        Estrategia.valueOf(rs.getString("estrategia")),
                        List.of(json.readValue(rs.getString("caminho"), Passo[].class)),
                        rs.getString("justificativa"), instante(rs, "criada_em")))
                .optional();
    }

    private static Map<String, Object> parametros(FiltroAvaliacoes f) {
        var parametros = new HashMap<String, Object>();
        parametros.put("sistema", f.sistemaId());
        parametros.put("status", f.status() == null ? null : f.status().name());
        parametros.put("situacao", f.situacao() == null ? null : f.situacao().name());
        return parametros;
    }

    private static Avaliacao ler(ResultSet rs, int linha) throws SQLException {
        return new Avaliacao(
                rs.getObject("id", UUID.class),
                new SistemaAvaliado(rs.getObject("sistema_id", UUID.class), rs.getString("sistema_nome"),
                        rs.getBoolean("sistema_excluido")),
                rs.getObject("modelo_id", UUID.class), rs.getString("identificador"),
                new AutorAvaliacao(rs.getObject("autor_id", UUID.class), rs.getString("autor_nome")),
                StatusAvaliacao.valueOf(rs.getString("status")), SituacaoAvaliacao.valueOf(rs.getString("situacao")),
                instante(rs, "criada_em"), instante(rs, "atualizada_em"), instante(rs, "concluida_em"),
                restricao(rs), rs.getLong("versao"));
    }

    private static RestricaoDeclarada restricao(ResultSet rs) throws SQLException {
        String conhecida = rs.getString("restricao_conhecida");
        return conhecida == null ? null
                : new RestricaoDeclarada(RestricaoConhecida.valueOf(conhecida), rs.getString("restricao_descricao"));
    }

    private static Instant instante(ResultSet rs, String coluna) throws SQLException {
        var valor = rs.getObject(coluna, OffsetDateTime.class);
        return valor == null ? null : valor.toInstant();
    }
}
