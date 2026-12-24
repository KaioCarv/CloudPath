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
        // A limpeza agendada agiria sobre os dados de outros testes. RetencaoTest a chama diretamente.
        System.setProperty("CLOUDPATH_RETENCAO_HABILITADA", "false");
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

    /** Versão criada a partir do modelo global, com um único critério: DC1, SIM para RETAIN e NAO para RETIRE. */
    public static UUID modelo(UUID organizacao, boolean publicado) throws SQLException {
        UUID id = UUID.randomUUID();
        return comoApp(organizacao, c -> {
            atualizar(c, """
                    insert into modelo_decisao
                        (id, organizacao_id, identificador, descricao, modelo_base_id, criado_em, atualizado_em)
                    values (?, ?, ?, 'Modelo sintético', ?, now(), now())
                    """, id, organizacao, "M-" + id, ArvoreWer.ID);
            atualizar(c, """
                    insert into no_decisao (id, modelo_id, tipo, codigo, dimensao, pergunta, estrategia) values
                        (gen_random_uuid(), ?1, 'CRITERIO', 'DC1', 'Dimensão', 'Pergunta?', null),
                        (gen_random_uuid(), ?1, 'ESTRATEGIA', 'RETAIN', null, null, 'RETAIN'),
                        (gen_random_uuid(), ?1, 'ESTRATEGIA', 'RETIRE', null, null, 'RETIRE')
                    """.replace("?1", "'" + id + "'"));
            atualizar(c, """
                    insert into transicao (id, modelo_id, origem_no_id, resposta, destino_no_id)
                    select gen_random_uuid(), o.modelo_id, o.id, case d.codigo when 'RETAIN' then 'SIM' else 'NAO' end, d.id
                      from no_decisao o join no_decisao d on d.modelo_id = o.modelo_id and d.tipo = 'ESTRATEGIA'
                     where o.modelo_id = ? and o.tipo = 'CRITERIO'
                    """, id);
            atualizar(c, """
                    update modelo_decisao set no_inicial_id =
                        (select n.id from no_decisao n where n.modelo_id = modelo_decisao.id and n.codigo = 'DC1')
                     where id = ?
                    """, id);
            if (publicado) {
                publicarModelo(c, id);
            }
            return id;
        });
    }

    public static int publicarModelo(Connection conexao, UUID id) throws SQLException {
        return atualizar(conexao,
                "update modelo_decisao set status = 'PUBLICADO', publicado_em = now() where id = ?", id);
    }

    /** Rascunho sem respostas. */
    public static UUID avaliacao(UUID organizacao, UUID sistema, UUID modelo, UUID autor) throws SQLException {
        UUID id = UUID.randomUUID();
        return comoApp(organizacao, c -> {
            atualizar(c, """
                    insert into avaliacao
                        (id, organizacao_id, sistema_id, modelo_id, autor_id, snapshot_ativo, criada_em, atualizada_em)
                    values (?, ?, ?, ?, ?, '{"nome":"Sistema","descricao":"Sistema sintético","ambiente":"PRODUCAO",
                        "criticidade":"MEDIA","tecnologias":[],"dependencias":[],"dependentes":[]}', now(), now())
                    """, id, organizacao, sistema, modelo, autor);
            return id;
        });
    }

    public static int responder(Connection conexao, UUID avaliacao, String criterio, String valor)
            throws SQLException {
        return atualizar(conexao, """
                insert into resposta (organizacao_id, avaliacao_id, modelo_id, no_id, valor, respondida_em)
                select a.organizacao_id, a.id, a.modelo_id, n.id, ?, now()
                  from avaliacao a join no_decisao n on n.modelo_id = a.modelo_id and n.codigo = ? where a.id = ?
                """, valor, criterio, avaliacao);
    }

    public static int recomendar(Connection conexao, UUID avaliacao) throws SQLException {
        return atualizar(conexao, """
                insert into recomendacao
                    (organizacao_id, avaliacao_id, estrategia, caminho_json, justificativa, criada_em)
                select organizacao_id, id, 'RETAIN', '[{"criterio":"DC1","resposta":"SIM"}]', 'Sintética', now()
                  from avaliacao where id = ?
                """, avaliacao);
    }

    public static int concluir(Connection conexao, UUID avaliacao) throws SQLException {
        return atualizar(conexao, """
                update avaliacao set status = 'CONCLUIDA', concluida_em = now(), restricao_conhecida = 'NAO' where id = ?
                """, avaliacao);
    }

    /** Concluída com DC1 = SIM e recomendação RETAIN. O modelo é o de {@link #modelo}. */
    public static UUID avaliacaoConcluida(UUID organizacao, UUID sistema, UUID modelo, UUID autor)
            throws SQLException {
        UUID id = avaliacao(organizacao, sistema, modelo, autor);
        comoApp(organizacao, c -> responder(c, id, "DC1", "SIM") + recomendar(c, id) + concluir(c, id));
        return id;
    }

    public static int revisar(Connection conexao, UUID avaliacao, int numero, UUID gestor) throws SQLException {
        return atualizar(conexao, """
                insert into revisao (organizacao_id, recomendacao_id, numero, gestor_id, decisao, revisada_em)
                select organizacao_id, id, ?, ?, 'CONFIRMA', now() from recomendacao where avaliacao_id = ?
                """, numero, gestor, avaliacao);
    }

    public static int preRequisito(Connection conexao, UUID avaliacao, String tipo, UUID responsavel)
            throws SQLException {
        return atualizar(conexao, """
                insert into pre_requisito_aprovacao
                    (organizacao_id, avaliacao_id, tipo, descricao, responsavel_id, registrado_em)
                select organizacao_id, id, ?, 'Sintético', ?, now() from avaliacao where id = ?
                """, tipo, responsavel, avaliacao);
    }

    /** Espera até que outra transação aguarde uma trava, por exemplo a desta conexão. */
    public static void esperarBloqueio(Connection conexao) throws SQLException {
        for (int i = 0; i < 200; i++) {
            if (!textos(conexao, "select 1 from pg_locks where not granted").isEmpty()) {
                return;
            }
            textos(conexao, "select pg_sleep(0.05)");
        }
        throw new AssertionError("Nenhuma transação ficou aguardando");
    }

    public static List<String> acoesAuditadas(UUID organizacao) throws SQLException {
        return comoApp(organizacao, c -> textos(c, "select acao from auditoria order by ocorrida_em, acao"));
    }
}
