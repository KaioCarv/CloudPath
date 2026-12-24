package br.unirio.cloudpath.suporte;

import br.unirio.cloudpath.shared.seguranca.Perfil;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

/** PostgreSQL real com os mesmos papéis do Compose. Um contêiner por execução. */
public final class Banco {

    public static final String SENHA = "senha-sintetica-de-teste";
    private static final String SENHA_OWNER = "owner-teste";
    private static final String SENHA_APP = "app-teste";
    private static final String HASH = new Argon2PasswordEncoder(16, 32, 1, 19_456, 2).encode(SENHA);

    @SuppressWarnings("resource")
    private static final PostgreSQLContainer CONTEINER = new PostgreSQLContainer("postgres:18-alpine")
            .withEnv("CLOUDPATH_DB_NOME", "cloudpath")
            .withEnv("CLOUDPATH_DB_OWNER_SENHA", SENHA_OWNER)
            .withEnv("CLOUDPATH_DB_APP_SENHA", SENHA_APP)
            .withCopyFileToContainer(
                    MountableFile.forHostPath("../infra/postgres/01-papeis.sh"),
                    "/docker-entrypoint-initdb.d/01-papeis.sh")
            .waitingFor(Wait.forLogMessage(".*database system is ready to accept connections.*\\s", 2));

    static {
        CONTEINER.start();
        System.setProperty("CLOUDPATH_DB_URL", url());
        System.setProperty("CLOUDPATH_DB_OWNER_SENHA", SENHA_OWNER);
        System.setProperty("CLOUDPATH_DB_APP_SENHA", SENHA_APP);
    }

    public record Pessoa(UUID id, UUID organizacaoId, String email) {}

    @FunctionalInterface
    public interface Operacao<T> {
        T executar(Connection conexao) throws SQLException;
    }

    private Banco() {}

    public static void iniciar() {
        // Carrega a classe e, com ela, o contêiner.
    }

    private static String url() {
        return "jdbc:postgresql://" + CONTEINER.getHost() + ":" + CONTEINER.getMappedPort(5432) + "/cloudpath";
    }

    /** SQL direto com o papel da aplicação. Contexto nulo equivale a nenhuma organização. */
    public static <T> T comoApp(UUID organizacao, Operacao<T> operacao) throws SQLException {
        return executar("cloudpath_app", SENHA_APP, organizacao, operacao);
    }

    public static <T> T comoDono(UUID organizacao, Operacao<T> operacao) throws SQLException {
        return executar("cloudpath_owner", SENHA_OWNER, organizacao, operacao);
    }

    private static <T> T executar(String papel, String senha, UUID organizacao, Operacao<T> operacao)
            throws SQLException {
        try (var conexao = DriverManager.getConnection(url(), papel, senha)) {
            conexao.setAutoCommit(false);
            if (organizacao != null) {
                atualizar(conexao, "select set_config('app.organizacao_id', ?, true)", organizacao.toString());
            }
            T resultado = operacao.executar(conexao);
            conexao.commit();
            return resultado;
        }
    }

    public static int atualizar(Connection conexao, String sql, Object... parametros) throws SQLException {
        try (var comando = conexao.prepareStatement(sql)) {
            for (int i = 0; i < parametros.length; i++) {
                comando.setObject(i + 1, parametros[i]);
            }
            return comando.execute() ? 0 : comando.getUpdateCount();
        }
    }

    public static List<String> textos(Connection conexao, String sql, Object... parametros) throws SQLException {
        try (var comando = conexao.prepareStatement(sql)) {
            for (int i = 0; i < parametros.length; i++) {
                comando.setObject(i + 1, parametros[i]);
            }
            var linhas = new ArrayList<String>();
            try (var rs = comando.executeQuery()) {
                while (rs.next()) {
                    linhas.add(rs.getString(1));
                }
            }
            return linhas;
        }
    }

    public static List<String> consultarComoApp(UUID organizacao, String sql, Object... parametros)
            throws SQLException {
        return comoApp(organizacao, c -> textos(c, sql, parametros));
    }

    public static UUID organizacao() throws SQLException {
        UUID id = UUID.randomUUID();
        return comoDono(id, c -> {
            atualizar(c, "insert into organizacao (id, nome) values (?, ?)", id, "Organização sintética " + id);
            return id;
        });
    }

    public static Pessoa pessoa(UUID organizacao, Perfil... perfis) throws SQLException {
        return pessoa(organizacao, "Pessoa sintética", perfis);
    }

    public static Pessoa pessoa(UUID organizacao, String nome, Perfil... perfis) throws SQLException {
        UUID id = UUID.randomUUID();
        String email = id + "@exemplo.test";
        return comoDono(organizacao, c -> {
            atualizar(c, "insert into usuario (id, organizacao_id, nome, email, senha_hash) values (?, ?, ?, ?, ?)",
                    id, organizacao, nome, email, HASH);
            for (Perfil p : perfis) {
                atualizar(c, "insert into usuario_perfil (usuario_id, perfil) values (?, ?)", id, p.name());
            }
            return new Pessoa(id, organizacao, email);
        });
    }

    public static Pessoa pessoaSemSenha(UUID organizacao, Perfil... perfis) throws SQLException {
        var pessoa = pessoa(organizacao, perfis);
        comoDono(organizacao, c -> atualizar(c, "update usuario set senha_hash = null where id = ?", pessoa.id()));
        return pessoa;
    }

    public static UUID sistema(UUID organizacao, String nome) throws SQLException {
        UUID id = UUID.randomUUID();
        return comoApp(organizacao, c -> {
            atualizar(c, """
                    insert into sistema
                        (id, organizacao_id, nome, descricao, ambiente, criticidade, criado_em, atualizado_em)
                    values (?, ?, ?, 'Sistema sintético', 'PRODUCAO', 'MEDIA', now(), now())
                    """, id, organizacao, nome);
            return id;
        });
    }

    public static UUID tecnologia(UUID organizacao, UUID sistema) throws SQLException {
        UUID id = UUID.randomUUID();
        return comoApp(organizacao, c -> {
            atualizar(c, """
                    insert into tecnologia_sistema
                        (id, organizacao_id, sistema_id, tipo, nome, criado_em, atualizado_em)
                    values (?, ?, ?, 'Linguagem', 'Java', now(), now())
                    """, id, organizacao, sistema);
            return id;
        });
    }

    /** Sem destino, a dependência é externa. */
    public static UUID dependencia(UUID organizacao, UUID origem, UUID destino) throws SQLException {
        UUID id = UUID.randomUUID();
        return comoApp(organizacao, c -> {
            atualizar(c, """
                    insert into dependencia
                        (id, organizacao_id, origem_id, destino_id, nome_externo, tipo, criticidade, descricao,
                         criado_em, atualizado_em)
                    values (?, ?, ?, ?, ?, 'API', 'ALTA', 'Dependência sintética', now(), now())
                    """, id, organizacao, origem, destino, destino == null ? "Serviço externo" : null);
            return id;
        });
    }

    public static List<String> acoesAuditadas(UUID organizacao) throws SQLException {
        return comoApp(organizacao, c -> textos(c, "select acao from auditoria order by ocorrida_em, acao"));
    }
}
