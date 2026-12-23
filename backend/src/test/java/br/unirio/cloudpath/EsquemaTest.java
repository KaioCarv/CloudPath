package br.unirio.cloudpath;

import static br.unirio.cloudpath.suporte.Banco.atualizar;
import static br.unirio.cloudpath.suporte.Banco.comoApp;
import static br.unirio.cloudpath.suporte.Banco.comoDono;
import static br.unirio.cloudpath.suporte.Banco.textos;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.unirio.cloudpath.shared.seguranca.Perfil;
import br.unirio.cloudpath.shared.tenant.ContextoOrganizacao;
import br.unirio.cloudpath.suporte.Banco;
import br.unirio.cloudpath.suporte.TesteDeApi;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

/** Garantias do banco verificadas com SQL direto (RNF02, RNF10, RNF15). */
class EsquemaTest extends TesteDeApi {

    private static final String SEM_PERMISSAO = "42501";

    @Autowired
    DataSource fonte;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    TransactionTemplate transacao;

    @Test
    void todaTabelaTemIsolamentoForcado() throws SQLException {
        var desprotegidas = comoDono(null, c -> textos(c, """
                select t.relname from pg_class t join pg_namespace n on n.oid = t.relnamespace
                 where n.nspname = 'public' and t.relkind in ('r', 'p') and t.relname <> 'flyway_schema_history'
                   and not (t.relrowsecurity and t.relforcerowsecurity and exists (
                       select 1 from pg_policy p where p.polrelid = t.oid and p.polname = 'isolamento_organizacao'))
                """));
        assertThat(desprotegidas).isEmpty();
    }

    @Test
    void papeisNaoContornamOIsolamento() throws SQLException {
        var privilegiados = comoDono(null, c -> textos(c, """
                select rolname from pg_roles where rolname like 'cloudpath%'
                   and (rolsuper or rolbypassrls or rolcreaterole or rolcreatedb)
                """));
        assertThat(privilegiados).isEmpty();
        var publicas = comoDono(null, c -> textos(c, """
                select p.proname from pg_proc p join pg_namespace n on n.oid = p.pronamespace
                 where n.nspname = 'public' and p.prosecdef and (
                     has_function_privilege('public', p.oid, 'execute')
                     or pg_get_userbyid(p.proowner) <> 'cloudpath_auth'
                     or coalesce(array_to_string(p.proconfig, ','), '') not like '%search_path=%')
                """));
        assertThat(publicas).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"organizacao", "usuario", "usuario_perfil", "sessao", "auditoria"})
    void T10_semContextoOuComContextoAlheioNaoHaLinhas(String tabela) throws Exception {
        UUID orgA = Banco.organizacao();
        UUID orgB = Banco.organizacao();
        entrar(Banco.pessoa(orgA, Perfil.ANALISTA));
        String coluna = tabela.equals("organizacao") ? "id" : "organizacao_id";
        String total = "select count(*) from " + tabela;
        String deA = total + " where " + coluna + " = ?";

        assertThat(Banco.consultarComoApp(orgA, deA, orgA)).isNotEqualTo(List.of("0"));
        assertThat(Banco.consultarComoApp(null, total)).containsExactly("0");
        assertThat(Banco.consultarComoApp(orgB, deA, orgA)).containsExactly("0");
        List<String> doDono = comoDono(null, c -> textos(c, total));
        assertThat(doDono).containsExactly("0");
    }

    @Test
    void naoGravaEmOutraOrganizacao() throws SQLException {
        UUID orgA = Banco.organizacao();
        UUID orgB = Banco.organizacao();
        assertarNegado(() -> comoApp(orgA, c -> atualizar(c,
                "insert into auditoria (id, organizacao_id, acao, ocorrida_em) values (?, ?, 'X', now())",
                UUID.randomUUID(), orgB)));
    }

    @Test
    void chaveCompostaImpedeSessaoParaUsuarioDeOutraOrganizacao() throws SQLException {
        UUID orgA = Banco.organizacao();
        var pessoaB = Banco.pessoa(Banco.organizacao(), Perfil.ANALISTA);
        assertThatThrownBy(() -> comoApp(orgA, c -> atualizar(c, """
                insert into sessao (id, organizacao_id, usuario_id, familia_id, tipo, token_hash,
                                    criada_em, expira_em, familia_expira_em)
                values (?, ?, ?, ?, 'ACESSO', sha256(?::text::bytea), now(), now() + interval '1 min', now() + interval '1 day')
                """, UUID.randomUUID(), orgA, pessoaB.id(), UUID.randomUUID(), UUID.randomUUID().toString())))
                .isInstanceOfSatisfying(SQLException.class, e -> assertThat(e.getSQLState()).isEqualTo("23503"));
    }

    @Test
    void conexaoReaproveitadaNaoConservaAOrganizacao() throws Exception {
        UUID org = Banco.organizacao();
        ContextoOrganizacao.executarComo(org, () -> transacao.execute(s ->
                assertThat(jdbc.sql("select count(*) from organizacao").query(Long.class).single()).isEqualTo(1)));
        // Esvazia o pool para passar por todas as conexões já usadas.
        var conexoes = new java.util.ArrayList<java.sql.Connection>();
        try {
            for (int i = 0; i < 15; i++) {
                conexoes.add(fonte.getConnection());
            }
            for (var c : conexoes) {
                assertThat(textos(c, "select count(*) from organizacao")).containsExactly("0");
            }
        } finally {
            for (var c : conexoes) {
                c.close();
            }
        }
    }

    @Test
    void organizacoesSimultaneasNaoSeMisturam() throws Exception {
        List<UUID> orgs = List.of(Banco.organizacao(), Banco.organizacao(), Banco.organizacao());
        try (var executor = Executors.newFixedThreadPool(12)) {
            var tarefas = IntStream.range(0, 600).<Callable<Boolean>>mapToObj(i -> () -> {
                UUID org = orgs.get(i % 3);
                return ContextoOrganizacao.executarComo(org, () -> transacao.execute(s ->
                        jdbc.sql("select id from organizacao").query(UUID.class).list().equals(List.of(org))));
            }).toList();
            for (var futuro : executor.invokeAll(tarefas)) {
                assertThat(futuro.get()).isTrue();
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"update auditoria set acao = 'X'", "delete from auditoria", "truncate auditoria"})
    void auditoriaAceitaSomenteInsercao(String comando) throws Exception {
        var pessoa = Banco.pessoa(Banco.organizacao(), Perfil.ANALISTA);
        entrar(pessoa);
        assertarNegado(() -> comoApp(pessoa.organizacaoId(), c -> atualizar(c, comando)));
        assertarNegado(() -> comoDono(pessoa.organizacaoId(), c -> atualizar(c, comando)));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "update organizacao set nome = 'X'", "insert into organizacao (id, nome) values (gen_random_uuid(), 'X')",
        "update sessao set expira_em = now()", "delete from sessao", "set role cloudpath_auth"})
    void aplicacaoTemPrivilegiosMinimos(String comando) throws SQLException {
        UUID org = Banco.organizacao();
        assertarNegado(() -> comoApp(org, c -> atualizar(c, comando)));
    }

    private static void assertarNegado(Callable<?> acao) {
        assertThatThrownBy(acao::call).isInstanceOfSatisfying(SQLException.class,
                e -> assertThat(e.getSQLState()).isEqualTo(SEM_PERMISSAO));
    }
}
