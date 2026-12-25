package br.unirio.cloudpath.identity.infrastructure;

import br.unirio.cloudpath.identity.domain.FinalidadeLink;
import br.unirio.cloudpath.identity.domain.TokenOpaco;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Senha e links de uso único (ADR 0009). Toda operação que encerra acessos bloqueia primeiro a linha
 * do usuário, na mesma ordem usada por login e renovação, para que nenhuma sessão escape.
 */
@Repository
public class ContaRepository {

    public record LinkSenha(
            UUID id, UUID organizacaoId, UUID usuarioId, String email, Instant expiraEm,
            boolean encerrado, boolean usuarioHabilitado) {

        public boolean vigente(Instant agora) {
            return usuarioHabilitado && !encerrado && agora.isBefore(expiraEm);
        }
    }

    private final JdbcClient jdbc;

    ContaRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<LinkSenha> buscarLink(TokenOpaco token) {
        return jdbc.sql("select * from auth_buscar_token_senha(?)")
                .param(token.hash())
                .query(ContaRepository::mapear)
                .optional();
    }

    /** Falso se o usuário não existe na organização vigente ou está desativado. */
    public boolean bloquearAtivo(UUID usuarioId) {
        return jdbc.sql("select 1 from usuario where id = ? and ativo for no key update")
                .param(usuarioId).query(Integer.class).optional().isPresent();
    }

    /** Serializa as alterações de usuários da organização até o fim da transação. */
    public void serializarGestao(UUID organizacaoId) {
        jdbc.sql("select 1 from pg_advisory_xact_lock(hashtextextended(?, 0))")
                .param("gestao-usuarios:" + organizacaoId).query(Integer.class).single();
    }

    public void inserirLink(
            UUID organizacaoId, UUID usuarioId, FinalidadeLink finalidade, TokenOpaco token, Instant agora, Instant fim) {
        jdbc.sql("""
                insert into token_redefinicao
                    (id, organizacao_id, usuario_id, finalidade, token_hash, criado_em, expira_em)
                values (?, ?, ?, ?, ?, ?, ?)
                """)
                .params(UUID.randomUUID(), organizacaoId, usuarioId, finalidade.name(), token.hash(),
                        Timestamp.from(agora), Timestamp.from(fim))
                .update();
    }

    public void invalidarLinks(UUID usuarioId, Instant agora) {
        jdbc.sql("""
                update token_redefinicao set invalidado_em = ?
                 where usuario_id = ? and usado_em is null and invalidado_em is null
                """)
                .params(Timestamp.from(agora), usuarioId)
                .update();
    }

    /** Atômico: de dois usos simultâneos, só um obtém {@code true}. */
    public boolean consumirLink(UUID linkId, Instant agora) {
        return jdbc.sql("""
                update token_redefinicao set usado_em = ?
                 where id = ? and usado_em is null and invalidado_em is null and expira_em > ?
                """)
                .params(Timestamp.from(agora), linkId, Timestamp.from(agora))
                .update() == 1;
    }

    public boolean gravarSenha(UUID usuarioId, String hash, Instant agora) {
        return jdbc.sql("update usuario set senha_hash = ?, atualizado_em = ? where id = ? and ativo")
                .params(hash, Timestamp.from(agora), usuarioId)
                .update() == 1;
    }

    /** Falso também se a senha mudou depois de conferida, para não desfazer a troca de outra pessoa ou aba. */
    public boolean trocarSenha(UUID usuarioId, String hashConferido, String hash, Instant agora) {
        return jdbc.sql("""
                update usuario set senha_hash = ?, atualizado_em = ? where id = ? and ativo and senha_hash = ?
                """)
                .params(hash, Timestamp.from(agora), usuarioId, hashConferido)
                .update() == 1;
    }

    private static LinkSenha mapear(ResultSet rs, int linha) throws SQLException {
        return new LinkSenha(
                rs.getObject("token_id", UUID.class),
                rs.getObject("organizacao_id", UUID.class),
                rs.getObject("usuario_id", UUID.class),
                rs.getString("email"),
                rs.getTimestamp("expira_em").toInstant(),
                rs.getTimestamp("usado_em") != null || rs.getTimestamp("invalidado_em") != null,
                rs.getBoolean("habilitado"));
    }
}
