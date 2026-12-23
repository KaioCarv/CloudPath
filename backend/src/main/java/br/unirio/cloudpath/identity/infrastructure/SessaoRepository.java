package br.unirio.cloudpath.identity.infrastructure;

import br.unirio.cloudpath.identity.domain.TipoToken;
import br.unirio.cloudpath.identity.domain.TokenOpaco;
import br.unirio.cloudpath.shared.seguranca.Perfil;
import br.unirio.cloudpath.shared.seguranca.UsuarioAutenticado;
import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class SessaoRepository {

    public record Credencial(UUID usuarioId, UUID organizacaoId, String senhaHash, boolean habilitado) {}

    public record Sessao(
            UUID id,
            UUID familiaId,
            TipoToken tipo,
            Instant expiraEm,
            Instant familiaExpiraEm,
            boolean usada,
            boolean revogada,
            boolean usuarioHabilitado,
            UsuarioAutenticado usuario) {

        /** Não considera uso anterior: refresh já usado segue a regra de reuso. */
        public boolean vigente(Instant agora) {
            return usuarioHabilitado && !revogada && agora.isBefore(expiraEm);
        }
    }

    public record NovaSessao(
            UUID organizacaoId,
            UUID usuarioId,
            UUID familiaId,
            TipoToken tipo,
            TokenOpaco token,
            Instant criadaEm,
            Instant expiraEm,
            Instant familiaExpiraEm) {}

    private final JdbcClient jdbc;

    SessaoRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Credencial> buscarCredencial(String email) {
        return jdbc.sql("select * from auth_buscar_credencial(?)")
                .param(email)
                .query((rs, n) -> new Credencial(
                        rs.getObject("usuario_id", UUID.class),
                        rs.getObject("organizacao_id", UUID.class),
                        rs.getString("senha_hash"),
                        rs.getBoolean("habilitado")))
                .optional();
    }

    public Optional<Sessao> buscar(TokenOpaco token) {
        return jdbc.sql("select * from auth_buscar_sessao(?)")
                .param(token.hash())
                .query(SessaoRepository::mapear)
                .optional();
    }

    public void inserir(NovaSessao s) {
        jdbc.sql("""
                insert into sessao (id, organizacao_id, usuario_id, familia_id, tipo, token_hash,
                                    criada_em, expira_em, familia_expira_em)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)
                .params(UUID.randomUUID(), s.organizacaoId(), s.usuarioId(), s.familiaId(), s.tipo().name(),
                        s.token().hash(), Timestamp.from(s.criadaEm()), Timestamp.from(s.expiraEm()),
                        Timestamp.from(s.familiaExpiraEm()))
                .update();
    }

    /** Atômico: de duas renovações simultâneas com o mesmo token, só uma obtém {@code true}. */
    public boolean consumir(UUID sessaoId, Instant agora) {
        return jdbc.sql("""
                update sessao set usada_em = ?
                 where id = ? and usada_em is null and revogada_em is null
                """)
                .params(Timestamp.from(agora), sessaoId)
                .update() == 1;
    }

    /** Momento do primeiro uso. Vazio se a sessão foi revogada nesse intervalo. */
    public Optional<Instant> primeiroUso(UUID sessaoId) {
        return jdbc.sql("select usada_em from sessao where id = ? and revogada_em is null and usada_em is not null")
                .param(sessaoId)
                .query((rs, n) -> rs.getTimestamp(1).toInstant())
                .optional();
    }

    public void revogarFamilia(UUID familiaId, Instant agora) {
        jdbc.sql("update sessao set revogada_em = ? where familia_id = ? and revogada_em is null")
                .params(Timestamp.from(agora), familiaId)
                .update();
    }

    public void revogarDoUsuario(UUID usuarioId, Instant agora) {
        jdbc.sql("update sessao set revogada_em = ? where usuario_id = ? and revogada_em is null")
                .params(Timestamp.from(agora), usuarioId)
                .update();
    }

    /**
     * Impede que senha e situação mudem até o fim da transação que cria a sessão. Falso se o usuário
     * já foi desativado.
     */
    public boolean bloquearHabilitado(UUID usuarioId) {
        return jdbc.sql("select 1 from usuario where id = ? and ativo for share")
                .param(usuarioId).query(Integer.class).optional().isPresent();
    }

    /** Como {@link #bloquearHabilitado}, e falso também se a senha mudou depois de conferida. */
    public boolean bloquearComSenha(UUID usuarioId, String senhaHash) {
        return jdbc.sql("select 1 from usuario where id = ? and ativo and senha_hash = ? for share")
                .params(usuarioId, senhaHash).query(Integer.class).optional().isPresent();
    }

    private static Sessao mapear(ResultSet rs, int linha) throws SQLException {
        Array perfis = rs.getArray("perfis");
        return new Sessao(
                rs.getObject("sessao_id", UUID.class),
                rs.getObject("familia_id", UUID.class),
                TipoToken.valueOf(rs.getString("tipo")),
                rs.getTimestamp("expira_em").toInstant(),
                rs.getTimestamp("familia_expira_em").toInstant(),
                rs.getTimestamp("usada_em") != null,
                rs.getTimestamp("revogada_em") != null,
                rs.getBoolean("habilitado"),
                new UsuarioAutenticado(
                        rs.getObject("usuario_id", UUID.class),
                        rs.getString("nome"),
                        rs.getString("email"),
                        rs.getObject("organizacao_id", UUID.class),
                        rs.getString("organizacao_nome"),
                        Arrays.stream((String[]) perfis.getArray()).map(Perfil::valueOf).collect(Collectors.toSet())));
    }
}
