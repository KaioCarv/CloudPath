package br.unirio.cloudpath;

import static br.unirio.cloudpath.suporte.Banco.atualizar;
import static br.unirio.cloudpath.suporte.Banco.comoApp;
import static br.unirio.cloudpath.suporte.Banco.comoDono;
import static br.unirio.cloudpath.suporte.Banco.textos;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.unirio.cloudpath.shared.seguranca.Perfil;
import br.unirio.cloudpath.shared.tenant.ContextoOrganizacao;
import br.unirio.cloudpath.suporte.ArvoreWer;
import br.unirio.cloudpath.suporte.Banco;
import br.unirio.cloudpath.suporte.TesteDeApi;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.IntStream;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

/** Garantias do banco verificadas com SQL direto (RNF02, RNF10, RNF15). */
class EsquemaTest extends TesteDeApi {

    private static final String SEM_PERMISSAO = "42501";
    private static final String EXECUCAO_DE_RETENCAO = """
            insert into execucao_retencao
                (organizacao_id, dia, situacao, executada_em, auditoria_dias, sessao_dias, sistema_dias,
                 auditorias_removidas, sessoes_removidas, sistemas_removidos, link_senha_dias, links_senha_removidos)
            values (organizacao_atual(), current_date, 'CONCLUIDA', now(), 365, 30, 90, 0, 0, 0, 30, 0)
            """;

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
    @ValueSource(strings = {"organizacao", "usuario", "usuario_perfil", "sessao", "token_redefinicao", "auditoria",
        "sistema", "tecnologia_sistema", "dependencia", "avaliacao", "resposta", "recomendacao", "pre_requisito_aprovacao",
        "revisao", "execucao_retencao"})
    void T10_semContextoOuComContextoAlheioNaoHaLinhas(String tabela) throws Exception {
        UUID orgA = Banco.organizacao();
        UUID orgB = Banco.organizacao();
        var pessoaA = Banco.pessoa(orgA, Perfil.ANALISTA);
        entrar(pessoaA);
        inserirToken(orgA, pessoaA.id());
        UUID sistemaA = Banco.sistema(orgA, "Sistema");
        Banco.tecnologia(orgA, sistemaA);
        Banco.dependencia(orgA, sistemaA, null);
        UUID concluida = avaliacaoConcluida(orgA);
        UUID gestorA = Banco.pessoa(orgA, Perfil.GESTOR).id();
        comoApp(orgA, c -> Banco.preRequisito(c, concluida, "ANALISE_RESTRICAO", gestorA)
                + Banco.revisar(c, concluida, 1, gestorA) + atualizar(c, EXECUCAO_DE_RETENCAO));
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

    /** ADR 0010: nem o dono apaga registro antigo diretamente, e nem a função de limpeza alcança o recente. */
    @Test
    void D10_auditoriaSoSaiPelaLimpezaENuncaARecente() throws SQLException {
        UUID org = Banco.organizacao();
        String inserir = "insert into auditoria (id, organizacao_id, acao, ocorrida_em)"
                + " values (gen_random_uuid(), organizacao_atual(), ?, now() - make_interval(days => ?))";
        comoApp(org, c -> atualizar(c, inserir, "ANTIGA", 400) + atualizar(c, inserir, "RECENTE", 29));
        String apagarAntiga = "delete from auditoria where acao = 'ANTIGA'";
        assertarNegado(() -> comoApp(org, c -> atualizar(c, apagarAntiga)));
        assertarNegado(() -> comoDono(org, c -> atualizar(c, apagarAntiga)));
        assertarNegado(() -> comoDono(org, c -> {
            atualizar(c, "set role cloudpath_auth");
            return atualizar(c, "delete from auditoria");
        }));
        assertThat(Banco.consultarComoApp(org, "select expurgar_auditoria(now() - interval '30 days')"))
                .containsExactly("1");
        assertThat(Banco.acoesAuditadas(org)).containsExactly("RECENTE");
    }

    @ParameterizedTest
    @CsvSource({"expurgar_auditoria, 29 days", "expurgar_sessoes, 23 hours", "expurgar_sistemas, 6 days",
        "expurgar_links_senha, 23 hours"})
    void D10_bancoRecusaPrazoAbaixoDoMinimo(String funcao, String prazo) throws SQLException {
        UUID org = Banco.organizacao();
        for (String limite : List.of("now() - interval '" + prazo + "'", "null::timestamptz", "'infinity'::timestamptz")) {
            assertarErro("22023", () -> Banco.consultarComoApp(org, "select " + funcao + "(" + limite + ")"));
        }
    }

    @Test
    void T10_limpezaNaoAlcancaOutraOrganizacaoNemAgeSemContexto() throws SQLException {
        UUID dona = Banco.organizacao();
        UUID pessoa = Banco.pessoa(dona, Perfil.ANALISTA).id();
        UUID sistema = Banco.sistema(dona, "Excluído");
        comoApp(dona, c -> atualizar(c, "update sistema set excluido_em = now() - interval '400 days' where id = ?", sistema)
                + atualizar(c, "insert into auditoria (id, organizacao_id, acao, ocorrida_em)"
                        + " values (gen_random_uuid(), organizacao_atual(), 'ANTIGA', now() - interval '400 days')")
                + atualizar(c, """
                        insert into sessao (id, organizacao_id, usuario_id, familia_id, tipo, token_hash, criada_em,
                                            expira_em, familia_expira_em)
                        values (gen_random_uuid(), organizacao_atual(), ?, gen_random_uuid(), 'ACESSO',
                                sha256(?::text::bytea), now() - interval '400 days', now() - interval '399 days',
                                now() - interval '399 days')
                        """, pessoa, pessoa.toString())
                + atualizar(c, """
                        insert into token_redefinicao
                            (id, organizacao_id, usuario_id, finalidade, token_hash, criado_em, expira_em)
                        values (gen_random_uuid(), organizacao_atual(), ?, 'CONVITE', sha256(?::text::bytea),
                                now() - interval '400 days', now() - interval '399 days')
                        """, pessoa, pessoa.toString()));
        String limpar = "select expurgar_auditoria(now() - interval '31 days') || '/'"
                + " || expurgar_sessoes(now() - interval '31 days') || '/'"
                + " || expurgar_links_senha(now() - interval '31 days') || '/'"
                + " || (select count(*) from expurgar_sistemas(now() - interval '31 days'))";
        assertThat(Banco.consultarComoApp(Banco.organizacao(), limpar)).containsExactly("0/0/0/0");
        assertThat(Banco.consultarComoApp(null, limpar)).containsExactly("0/0/0/0");
        assertThat(Banco.consultarComoApp(dona, limpar)).containsExactly("1/1/1/1");
    }

    @Test
    void D10_registroDaLimpezaEUnicoPorDiaESomenteInsercao() throws SQLException {
        UUID org = Banco.organizacao();
        comoApp(org, c -> atualizar(c, EXECUCAO_DE_RETENCAO));
        assertarErro("23505", () -> comoApp(org, c -> atualizar(c, EXECUCAO_DE_RETENCAO)));
        assertarErro("23514", () -> comoApp(org, c -> atualizar(c, EXECUCAO_DE_RETENCAO.replace("CONCLUIDA", "FALHA"))));
        assertarErro("23514", () -> comoApp(org, c -> atualizar(c,
                EXECUCAO_DE_RETENCAO.replace("current_date", "current_date + 1").replace("30, 0)", "30, null)"))));
        for (String comando : List.of("update execucao_retencao set sistema_dias = 1", "delete from execucao_retencao")) {
            assertarNegado(() -> comoDono(org, c -> atualizar(c, comando)));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "update organizacao set nome = 'X'", "insert into organizacao (id, nome) values (gen_random_uuid(), 'X')",
        "update sessao set expira_em = now()", "delete from sessao", "set role cloudpath_auth",
        "update usuario set organizacao_id = gen_random_uuid()", "delete from usuario",
        "insert into usuario (id, organizacao_id, nome, email, senha_hash) values (gen_random_uuid(), organizacao_atual(), 'X', 'x@x', 'x')",
        "update token_redefinicao set expira_em = now()", "delete from token_redefinicao",
        "delete from sistema", "update sistema set organizacao_id = gen_random_uuid()",
        "update tecnologia_sistema set sistema_id = gen_random_uuid()",
        "update dependencia set origem_id = gen_random_uuid()",
        "delete from modelo_decisao", "update modelo_decisao set organizacao_id = null",
        "update modelo_decisao set modelo_base_id = null", "update no_decisao set pergunta = 'X'",
        "update transicao set resposta = 'NAO'", "truncate modelo_decisao, no_decisao, transicao",
        "delete from avaliacao", "update avaliacao set autor_id = gen_random_uuid()",
        "update avaliacao set sistema_id = gen_random_uuid()", "update avaliacao set modelo_id = gen_random_uuid()",
        "delete from resposta", "update resposta set no_id = gen_random_uuid()",
        "delete from recomendacao", "update recomendacao set estrategia = 'RETIRE'",
        "truncate avaliacao, resposta, recomendacao",
        "delete from revisao", "update revisao set motivo = 'X'", "truncate revisao",
        "delete from pre_requisito_aprovacao", "update pre_requisito_aprovacao set descricao = 'X'",
        "truncate pre_requisito_aprovacao",
        "delete from execucao_retencao", "update execucao_retencao set dia = current_date", "truncate execucao_retencao",
        "insert into modelo_decisao (id, identificador, descricao, criado_em, atualizado_em)"
                + " values (gen_random_uuid(), 'Global-2', 'D', now(), now())"})
    void aplicacaoTemPrivilegiosMinimos(String comando) throws SQLException {
        UUID org = Banco.organizacao();
        assertarNegado(() -> comoApp(org, c -> atualizar(c, comando)));
    }

    @Test
    void RF23_umLinkVigentePorPessoa() throws SQLException {
        UUID org = Banco.organizacao();
        var pessoa = Banco.pessoa(org, Perfil.ANALISTA);
        inserirToken(org, pessoa.id());
        assertarErro("23505", () -> inserirToken(org, pessoa.id()));
        comoApp(org, c -> atualizar(c, "update token_redefinicao set invalidado_em = now()"));
        inserirToken(org, pessoa.id());
    }

    @Test
    void RF23_linkEncerradoNaoVoltaAValerEVencidoNaoPodeSerUsado() throws SQLException {
        UUID org = Banco.organizacao();
        var pessoa = Banco.pessoa(org, Perfil.ANALISTA);
        for (String coluna : List.of("usado_em", "invalidado_em")) {
            inserirToken(org, pessoa.id());
            comoApp(org, c -> atualizar(c, "update token_redefinicao set " + coluna + " = now()"
                    + " where usado_em is null and invalidado_em is null"));
            assertarNegado(() -> comoApp(org, c -> atualizar(c, "update token_redefinicao set " + coluna + " = null")));
        }
        inserirToken(org, pessoa.id());
        assertarErro("23514", () -> comoApp(org, c -> atualizar(c, "update token_redefinicao set usado_em = expira_em"
                + " where usado_em is null and invalidado_em is null")));
    }

    @Test
    void chaveCompostaImpedeTokenParaUsuarioDeOutraOrganizacao() throws SQLException {
        UUID org = Banco.organizacao();
        var alheia = Banco.pessoa(Banco.organizacao(), Perfil.ANALISTA);
        assertarErro("23503", () -> inserirToken(org, alheia.id()));
    }

    @Test
    void T10_escritaDeUsuarioNaoAlcancaOutraOrganizacao() throws SQLException {
        UUID org = Banco.organizacao();
        var alheia = Banco.pessoa(Banco.organizacao(), Perfil.ANALISTA);
        int alterados = comoApp(org, c -> atualizar(c, "update usuario set ativo = false where id = ?", alheia.id()));
        int apagados = comoApp(org, c -> atualizar(c, "delete from usuario_perfil where usuario_id = ?", alheia.id()));
        assertThat(alterados + apagados).isZero();
        assertarNegado(() -> comoApp(org, c -> atualizar(c,
                "insert into usuario (id, organizacao_id, nome, email) values (gen_random_uuid(), ?, 'X', 'x@x')",
                alheia.organizacaoId())));
        assertarErro("23503", () -> comoApp(org, c -> atualizar(c,
                "insert into usuario_perfil (usuario_id, perfil) values (?, 'ADMINISTRADOR')", alheia.id())));
    }

    @Test
    void visoesRespeitamOIsolamentoDeQuemConsulta() throws SQLException {
        var inseguras = comoDono(null, c -> textos(c, """
                select v.relname from pg_class v join pg_namespace n on n.oid = v.relnamespace
                 where n.nspname = 'public' and (v.relkind = 'm' or (v.relkind = 'v'
                   and coalesce(array_to_string(v.reloptions, ','), '') not like '%security_invoker=true%'))
                """));
        assertThat(inseguras).isEmpty();
        UUID org = Banco.organizacao();
        Banco.sistema(org, "Sistema");
        String total = "select count(*) from sistema_situacao";
        assertThat(Banco.consultarComoApp(org, total)).containsExactly("1");
        assertThat(Banco.consultarComoApp(null, total)).containsExactly("0");
        assertThat(Banco.consultarComoApp(Banco.organizacao(), total)).containsExactly("0");
    }

    @Test
    void T15_chaveCompostaImpedeVinculoComSistemaDeOutraOrganizacao() throws SQLException {
        UUID org = Banco.organizacao();
        UUID proprio = Banco.sistema(org, "Próprio");
        UUID alheio = Banco.sistema(Banco.organizacao(), "Alheio");
        assertarErro("23503", () -> Banco.dependencia(org, proprio, alheio));
        assertarErro("23503", () -> Banco.dependencia(org, alheio, null));
        assertarErro("23503", () -> Banco.tecnologia(org, alheio));
        UUID dependencia = Banco.dependencia(org, proprio, null);
        assertarErro("23503", () -> comoApp(org, c -> atualizar(c,
                "update dependencia set destino_id = ?, nome_externo = null where id = ?", alheio, dependencia)));
    }

    @Test
    void RF04_dependenciaTemUmUnicoDestinoDiferenteDaOrigem() throws SQLException {
        UUID org = Banco.organizacao();
        UUID a = Banco.sistema(org, "A");
        UUID b = Banco.sistema(org, "B");
        assertarErro("23514", () -> Banco.dependencia(org, a, a));
        UUID id = Banco.dependencia(org, a, b);
        assertarErro("23514", () -> comoApp(org, c -> atualizar(c,
                "update dependencia set nome_externo = 'X' where id = ?", id)));
        assertarErro("23514", () -> comoApp(org, c -> atualizar(c,
                "update dependencia set destino_id = null where id = ?", id)));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "23502 | update sistema set descricao = null", "23514 | update sistema set descricao = ' '",
        "23514 | update sistema set ambiente = 'NUVEM'", "23514 | update sistema set criticidade = 'URGENTE'",
        "23502 | update dependencia set descricao = null", "23514 | update dependencia set tipo = ' '",
        "23514 | update dependencia set criticidade = 'URGENTE'", "22001 | update dependencia set tipo = repeat('x', 81)",
        "23514 | update tecnologia_sistema set tipo = ' '", "23502 | update tecnologia_sistema set tipo = null",
        "22001 | update tecnologia_sistema set tipo = repeat('x', 81)"})
    void D13_bancoRecusaValorForaDoDefinido(String estado, String comando) throws SQLException {
        UUID org = Banco.organizacao();
        UUID sistema = Banco.sistema(org, "Sistema");
        Banco.tecnologia(org, sistema);
        Banco.dependencia(org, sistema, null);
        assertarErro(estado, () -> comoApp(org, c -> atualizar(c, comando)));
    }

    @Test
    void T10_escritaNoInventarioNaoAlcancaOutraOrganizacao() throws SQLException {
        UUID dona = Banco.organizacao();
        UUID sistema = Banco.sistema(dona, "Sistema");
        Banco.tecnologia(dona, sistema);
        Banco.dependencia(dona, sistema, null);
        UUID outra = Banco.organizacao();
        for (String comando : List.of("update sistema set nome = 'X'", "delete from tecnologia_sistema",
                "update tecnologia_sistema set nome = 'X'", "delete from dependencia",
                "update dependencia set criticidade = 'BAIXA'")) {
            int alterados = comoApp(outra, c -> atualizar(c, comando));
            assertThat(alterados).as(comando).isZero();
        }
        assertarNegado(() -> comoApp(outra, c -> atualizar(c, """
                insert into sistema
                    (id, organizacao_id, nome, descricao, ambiente, criticidade, criado_em, atualizado_em)
                values (gen_random_uuid(), ?, 'X', 'X', 'PRODUCAO', 'BAIXA', now(), now())
                """, dona)));
    }

    /** Nós e transições não têm organizacao_id: a organização é a do modelo. */
    @ParameterizedTest
    @CsvSource({"modelo_decisao, id", "no_decisao, modelo_id", "transicao, modelo_id"})
    void T10_modeloDaOrganizacaoNaoApareceParaOutraENaoHaLeituraSemContexto(String tabela, String coluna)
            throws SQLException {
        UUID org = Banco.organizacao();
        UUID modelo = Banco.modelo(org, true);
        String doModelo = "select count(*) from " + tabela + " where " + coluna + " = ?";
        assertThat(Banco.consultarComoApp(org, doModelo, modelo)).isNotEqualTo(List.of("0"));
        assertThat(Banco.consultarComoApp(Banco.organizacao(), doModelo, modelo)).containsExactly("0");
        assertThat(Banco.consultarComoApp(Banco.organizacao(), doModelo, ArvoreWer.ID)).isNotEqualTo(List.of("0"));
        assertThat(Banco.consultarComoApp(null, "select count(*) from " + tabela)).containsExactly("0");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "update modelo_decisao set descricao = 'X' where id = ?",
        "update modelo_decisao set status = 'RASCUNHO', publicado_em = null where id = ?",
        "update modelo_decisao set no_inicial_id = null where id = ?", "delete from modelo_decisao where id = ?",
        "update no_decisao set pergunta = 'X' where modelo_id = ?", "delete from no_decisao where modelo_id = ?",
        "update transicao set resposta = 'NAO' where modelo_id = ?", "delete from transicao where modelo_id = ?",
        "insert into no_decisao (modelo_id, tipo, codigo, estrategia) values (?, 'ESTRATEGIA', 'REHOST', 'REHOST')"})
    void RF14_modeloPublicadoEImutavelTambemParaODono(String comando) throws SQLException {
        UUID org = Banco.organizacao();
        UUID modelo = Banco.modelo(org, true);
        String conteudo = "select m::text || coalesce((select string_agg(n::text, '|' order by n.id) from no_decisao n"
                + " where n.modelo_id = m.id), '') || (select string_agg(t::text, '|' order by t.id) from transicao t"
                + " where t.modelo_id = m.id) from modelo_decisao m where m.id = ?";
        var antes = Banco.consultarComoApp(org, conteudo, modelo);
        assertarNegado(() -> comoApp(org, c -> atualizar(c, comando, modelo)));
        assertarNegado(() -> comoDono(org, c -> atualizar(c, comando, modelo)));
        assertThat(Banco.consultarComoApp(org, conteudo, modelo)).isEqualTo(antes);
    }

    /** O modelo global é lido por todos e não é alcançado por escrita alguma da aplicação. */
    @Test
    void D1_modeloGlobalEscapaDeQualquerEscrita() throws SQLException {
        UUID org = Banco.organizacao();
        for (String comando : List.of("update modelo_decisao set descricao = 'X' where id = ?",
                "delete from no_decisao where modelo_id = ?", "delete from transicao where modelo_id = ?")) {
            int alcancadas = comoApp(org, c -> atualizar(c, comando, ArvoreWer.ID));
            assertThat(alcancadas).as(comando).isZero();
        }
        assertarNegado(() -> comoApp(org, c -> atualizar(c,
                "insert into no_decisao (modelo_id, tipo, codigo, dimensao, pergunta) values (?, 'CRITERIO', 'DC13', 'D', 'P')",
                ArvoreWer.ID)));
        assertarNegado(() -> comoDono(null, c -> atualizar(c, "truncate modelo_decisao cascade")));
    }

    @Test
    void RF14_modeloNasceRascunhoComBasePublicadaEVisivel() throws SQLException {
        UUID org = Banco.organizacao();
        String inserir = "insert into modelo_decisao (id, organizacao_id, identificador, descricao, modelo_base_id,"
                + " criado_em, atualizado_em) values (gen_random_uuid(), ?, 'Versao-X', 'D', ?, now(), now())";
        UUID rascunho = Banco.modelo(org, false);
        UUID alheio = Banco.modelo(Banco.organizacao(), true);
        assertarNegado(() -> comoApp(org, c -> atualizar(c, inserir, org, rascunho)));
        assertarNegado(() -> comoApp(org, c -> atualizar(c, inserir, org, alheio)));
        assertarNegado(() -> comoApp(org, c -> atualizar(c, inserir, alheio, ArvoreWer.ID)));
        assertarNegado(() -> comoDono(org, c -> atualizar(c, """
                insert into modelo_decisao
                    (id, organizacao_id, identificador, descricao, status, publicado_em, criado_em, atualizado_em)
                values (gen_random_uuid(), ?, 'Versao-X', 'D', 'PUBLICADO', now(), now(), now())
                """, org)));
        comoApp(org, c -> atualizar(c, inserir, org, ArvoreWer.ID));
        assertarErro("23505", () -> comoApp(org, c -> atualizar(c, inserir, org, ArvoreWer.ID)));
    }

    @Test
    void T12_bancoRecusaTransicaoEntreModelosENoMalFormado() throws SQLException {
        UUID org = Banco.organizacao();
        UUID a = Banco.modelo(org, false);
        UUID b = Banco.modelo(org, false);
        assertarErro("23503", () -> comoApp(org, c -> {
            atualizar(c, "delete from transicao where modelo_id = ?", a);
            return atualizar(c, """
                    insert into transicao (modelo_id, origem_no_id, resposta, destino_no_id)
                    select o.modelo_id, o.id, 'SIM', d.id from no_decisao o, no_decisao d
                     where o.modelo_id = ? and o.codigo = 'DC1' and d.modelo_id = ? and d.codigo = 'RETAIN'
                    """, a, b);
        }));
        assertarErro("23503", () -> comoApp(org, c -> atualizar(c,
                "update modelo_decisao set no_inicial_id = (select id from no_decisao where modelo_id = ? limit 1) where id = ?",
                b, a)));
        assertarErro("23505", () -> comoApp(org, c -> atualizar(c,
                "insert into transicao (modelo_id, origem_no_id, resposta, destino_no_id)"
                        + " select modelo_id, origem_no_id, resposta, destino_no_id from transicao where modelo_id = ?", a)));
        for (String valores : List.of("'CRITERIO', 'X1', 'D', 'P', null", "'CRITERIO', 'DC9', null, 'P', null",
                "'CRITERIO', 'DC9', 'D', 'P', 'RETAIN'", "'ESTRATEGIA', 'REBUILD', null, null, 'REBUILD'",
                "'ESTRATEGIA', 'REHOST', null, null, null", "'ESTRATEGIA', 'REHOST', null, null, 'RETAIN'",
                "'OUTRO', 'DC9', 'D', 'P', null")) {
            assertarErro("23514", () -> comoApp(org, c -> atualizar(c,
                    "insert into no_decisao (modelo_id, tipo, codigo, dimensao, pergunta, estrategia) values (?, "
                            + valores + ")", a)));
        }
    }

    /** A publicação espera a edição em curso, e a edição seguinte encontra o modelo congelado. */
    @Test
    void RF14_publicacaoEEdicaoSimultaneasNaoSeCruzam() throws Exception {
        UUID org = Banco.organizacao();
        UUID modelo = Banco.modelo(org, false);
        String editar = "insert into no_decisao (modelo_id, tipo, codigo, estrategia) values (?, 'ESTRATEGIA', ?, ?)";
        try (var executor = Executors.newSingleThreadExecutor()) {
            var publicacao = comoApp(org, c -> {
                atualizar(c, editar, modelo, "REHOST", "REHOST");
                var futura = executor.submit(() -> comoApp(org, outra -> Banco.publicarModelo(outra, modelo)));
                assertThatThrownBy(() -> futura.get(700, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);
                return futura;
            });
            assertThat(publicacao.get(10, TimeUnit.SECONDS)).isEqualTo(1);
        }
        assertarNegado(() -> comoApp(org, c -> atualizar(c, editar, modelo, "REPURCHASE", "REPURCHASE")));
    }

    @Test
    void RN01_bancoSoAceitaAvaliacaoDeModeloPublicadoEVisivelQueNascaRascunho() throws SQLException {
        UUID org = Banco.organizacao();
        UUID sistema = Banco.sistema(org, "Sistema");
        UUID autor = Banco.pessoa(org, Perfil.ANALISTA).id();
        UUID rascunho = Banco.modelo(org, false);
        UUID alheio = Banco.modelo(Banco.organizacao(), true);
        for (UUID modelo : List.of(rascunho, alheio, UUID.randomUUID())) {
            assertarNegado(() -> Banco.avaliacao(org, sistema, modelo, autor));
        }
        Banco.avaliacao(org, sistema, ArvoreWer.ID, autor);
        Banco.avaliacao(org, sistema, Banco.modelo(org, true), autor);
        assertarNegado(() -> comoDono(org, c -> atualizar(c, """
                insert into avaliacao (id, organizacao_id, sistema_id, modelo_id, autor_id, status, snapshot_ativo,
                                       criada_em, atualizada_em, concluida_em)
                values (gen_random_uuid(), ?, ?, ?, ?, 'CONCLUIDA', '{}', now(), now(), now())
                """, org, sistema, ArvoreWer.ID, autor)));
    }

    @Test
    void T10_chavesCompostasImpedemAvaliacaoDeSistemaOuAutorAlheio() throws SQLException {
        UUID org = Banco.organizacao();
        UUID outra = Banco.organizacao();
        UUID sistema = Banco.sistema(org, "Sistema");
        UUID autor = Banco.pessoa(org, Perfil.ANALISTA).id();
        UUID sistemaAlheio = Banco.sistema(outra, "Alheio");
        UUID autorAlheio = Banco.pessoa(outra, Perfil.ANALISTA).id();
        assertarErro("23503", () -> Banco.avaliacao(org, sistemaAlheio, ArvoreWer.ID, autor));
        assertarErro("23503", () -> Banco.avaliacao(org, sistema, ArvoreWer.ID, autorAlheio));
        UUID alheia = Banco.avaliacao(outra, sistemaAlheio, ArvoreWer.ID, autorAlheio);
        String inserir = """
                insert into resposta (organizacao_id, avaliacao_id, modelo_id, no_id, valor, respondida_em)
                select ?, ?, modelo_id, id, 'SIM', now() from no_decisao where modelo_id = ? and codigo = 'DC5'
                """;
        assertarErro("23503", () -> comoApp(org, c -> atualizar(c, inserir, org, alheia, ArvoreWer.ID)));
        assertarNegado(() -> comoApp(org, c -> atualizar(c, inserir, outra, alheia, ArvoreWer.ID)));
        int alcancadas = comoApp(org, c -> atualizar(c, "update avaliacao set versao = 9 where id = ?", alheia));
        assertThat(alcancadas).isZero();
    }

    @Test
    void RN10_respostaSoReferenciaCriterioDoModeloDaAvaliacao() throws SQLException {
        UUID org = Banco.organizacao();
        UUID autor = Banco.pessoa(org, Perfil.ANALISTA).id();
        UUID modelo = Banco.modelo(org, true);
        UUID avaliacao = Banco.avaliacao(org, Banco.sistema(org, "Sistema"), modelo, autor);
        String inserir = """
                insert into resposta (organizacao_id, avaliacao_id, modelo_id, no_id, valor, respondida_em)
                select ?, ?, ?, id, 'SIM', now() from no_decisao where modelo_id = ? and codigo = ?
                """;
        // Critério de outro modelo, declarando o modelo da avaliação e, depois, o do próprio critério.
        assertarErro("23503", () -> comoApp(org, c -> atualizar(c, inserir, org, avaliacao, modelo, ArvoreWer.ID, "DC5")));
        assertarErro("23503", () -> comoApp(org, c -> atualizar(c, inserir, org, avaliacao, ArvoreWer.ID, ArvoreWer.ID, "DC5")));
        assertarErro("23514", () -> comoApp(org, c -> atualizar(c, inserir, org, avaliacao, modelo, modelo, "RETAIN")));
        int gravadas = comoApp(org, c -> Banco.responder(c, avaliacao, "DC1", "DESCONHECIDO"));
        assertThat(gravadas).isEqualTo(1);
        assertarErro("23505", () -> comoApp(org, c -> Banco.responder(c, avaliacao, "DC1", "SIM")));
        assertarErro("23514", () -> comoApp(org, c -> atualizar(c, "update resposta set valor = 'TALVEZ'")));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "update avaliacao set atualizada_em = now() where id = ?",
        "update avaliacao set status = 'RASCUNHO', concluida_em = null where id = ?",
        "update avaliacao set restricao_conhecida = 'NAO_VERIFICADA' where id = ?",
        "update avaliacao set snapshot_ativo = '{}' where id = ?", "delete from avaliacao where id = ?",
        "update resposta set valor = 'NAO' where avaliacao_id = ?",
        "update resposta set invalidada_em = now() where avaliacao_id = ?",
        "delete from resposta where avaliacao_id = ?",
        "insert into resposta (organizacao_id, avaliacao_id, modelo_id, no_id, valor, respondida_em)"
                + " select a.organizacao_id, a.id, a.modelo_id, n.id, 'SIM', now() from avaliacao a"
                + " join no_decisao n on n.modelo_id = a.modelo_id and n.codigo = 'DC1' where a.id = ?",
        "update recomendacao set estrategia = 'RETIRE' where avaliacao_id = ?",
        "delete from recomendacao where avaliacao_id = ?",
        "insert into recomendacao (organizacao_id, avaliacao_id, estrategia, caminho_json, justificativa, criada_em)"
                + " select organizacao_id, id, 'RETIRE', '[]', 'X', now() from avaliacao where id = ?"})
    void T16_avaliacaoConcluidaEImutavelTambemParaODono(String comando) throws SQLException {
        UUID org = Banco.organizacao();
        UUID id = avaliacaoConcluida(org);
        String conteudo = "select a::text || r::text || c::text from avaliacao a join resposta r on r.avaliacao_id = a.id"
                + " join recomendacao c on c.avaliacao_id = a.id where a.id = ?";
        var antes = Banco.consultarComoApp(org, conteudo, id);
        assertThat(antes).hasSize(1);
        assertarNegado(() -> comoApp(org, c -> atualizar(c, comando, id)));
        assertarNegado(() -> comoDono(org, c -> atualizar(c, comando, id)));
        assertThat(Banco.consultarComoApp(org, conteudo, id)).isEqualTo(antes);
    }

    @ParameterizedTest
    @ValueSource(strings = {"truncate avaliacao, resposta, recomendacao, revisao, pre_requisito_aprovacao",
        "truncate resposta", "truncate recomendacao cascade"})
    void T16_nemODonoEsvaziaAsAvaliacoes(String comando) {
        assertarNegado(() -> comoDono(null, c -> atualizar(c, comando)));
    }

    @Test
    void RF10_conclusaoERecomendacaoSoExistemJuntas() throws SQLException {
        UUID org = Banco.organizacao();
        UUID autor = Banco.pessoa(org, Perfil.ANALISTA).id();
        UUID id = Banco.avaliacao(org, Banco.sistema(org, "Sistema"), Banco.modelo(org, true), autor);
        assertarNegado(() -> comoApp(org, c -> Banco.concluir(c, id)));
        assertarNegado(() -> comoApp(org, c -> Banco.recomendar(c, id)));
        assertThat(Banco.consultarComoApp(org, "select count(*) from recomendacao")).containsExactly("0");
        comoApp(org, c -> Banco.recomendar(c, id) + Banco.concluir(c, id));
        assertThat(Banco.consultarComoApp(org, "select status from avaliacao")).containsExactly("CONCLUIDA");
    }

    /** A conclusão espera a resposta em curso, e a resposta seguinte encontra a avaliação congelada. */
    @Test
    void RN04_respostaEConclusaoSimultaneasNaoSeCruzam() throws Exception {
        UUID org = Banco.organizacao();
        UUID autor = Banco.pessoa(org, Perfil.ANALISTA).id();
        UUID id = Banco.avaliacao(org, Banco.sistema(org, "Sistema"), Banco.modelo(org, true), autor);
        try (var executor = Executors.newSingleThreadExecutor()) {
            var conclusao = comoApp(org, c -> {
                Banco.responder(c, id, "DC1", "SIM");
                var futura = executor.submit(
                        () -> comoApp(org, outra -> Banco.recomendar(outra, id) + Banco.concluir(outra, id)));
                assertThatThrownBy(() -> futura.get(700, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);
                return futura;
            });
            assertThat(conclusao.get(10, TimeUnit.SECONDS)).isEqualTo(2);
        }
        assertarNegado(() -> comoApp(org, c -> atualizar(c, "update resposta set valor = 'NAO'")));
    }

    @Test
    void D5_situacaoSegueAAvaliacaoCriadaMaisRecentemente() throws SQLException {
        UUID org = Banco.organizacao();
        UUID sistema = Banco.sistema(org, "Sistema");
        UUID autor = Banco.pessoa(org, Perfil.ANALISTA).id();
        UUID modelo = Banco.modelo(org, true);
        String situacao = "select situacao from sistema_situacao where sistema_id = ?";
        assertThat(Banco.consultarComoApp(org, situacao, sistema)).containsExactly("SEM_AVALIACAO");
        UUID primeira = Banco.avaliacao(org, sistema, modelo, autor);
        assertThat(Banco.consultarComoApp(org, situacao, sistema)).containsExactly("EM_RASCUNHO");
        comoApp(org, c -> Banco.recomendar(c, primeira) + Banco.concluir(c, primeira));
        assertThat(Banco.consultarComoApp(org, situacao, sistema)).containsExactly("AGUARDANDO_REVISAO");
        UUID segunda = Banco.avaliacao(org, sistema, modelo, autor);
        UUID terceira = Banco.avaliacao(org, sistema, modelo, autor);
        assertThat(Banco.consultarComoApp(org, situacao, sistema)).containsExactly("EM_RASCUNHO");
        // Vale a data de criação, e não a de conclusão.
        comoApp(org, c -> Banco.recomendar(c, segunda) + Banco.concluir(c, segunda));
        assertThat(Banco.consultarComoApp(org, situacao, sistema)).containsExactly("EM_RASCUNHO");
        comoApp(org, c -> Banco.recomendar(c, terceira) + Banco.concluir(c, terceira));
        assertThat(Banco.consultarComoApp(org, situacao, sistema)).containsExactly("AGUARDANDO_REVISAO");
        // Revisar uma avaliação antiga não muda a situação; revisar a última, sim.
        UUID gestor = Banco.pessoa(org, Perfil.GESTOR).id();
        comoApp(org, c -> Banco.revisar(c, segunda, 1, gestor));
        assertThat(Banco.consultarComoApp(org, situacao, sistema)).containsExactly("AGUARDANDO_REVISAO");
        comoApp(org, c -> Banco.revisar(c, terceira, 1, gestor));
        assertThat(Banco.consultarComoApp(org, situacao, sistema)).containsExactly("REVISADA");
        Banco.avaliacao(org, sistema, modelo, autor);
        assertThat(Banco.consultarComoApp(org, situacao, sistema)).containsExactly("EM_RASCUNHO");
    }

    @Test
    void D3_conclusaoExigeDeclaracaoCoerenteERascunhoNaoATem() throws SQLException {
        UUID org = Banco.organizacao();
        UUID autor = Banco.pessoa(org, Perfil.ANALISTA).id();
        UUID id = Banco.avaliacao(org, Banco.sistema(org, "Sistema"), Banco.modelo(org, true), autor);
        String concluir = "update avaliacao set status = 'CONCLUIDA', concluida_em = now()";
        assertarNegado(() -> comoApp(org, c -> Banco.recomendar(c, id) + atualizar(c, concluir)));
        for (String declaracao : List.of("restricao_conhecida = 'SIM'", "restricao_conhecida = 'TALVEZ'",
                "restricao_conhecida = 'SIM', restricao_descricao = ' '",
                "restricao_conhecida = 'NAO', restricao_descricao = 'X'")) {
            assertarErro("23514", () -> comoApp(org,
                    c -> Banco.recomendar(c, id) + atualizar(c, concluir + ", " + declaracao)));
        }
        assertarErro("23514", () -> comoApp(org, c -> atualizar(c, "update avaliacao set restricao_conhecida = 'NAO'")));
        assertarErro("23514", () -> comoApp(org, c -> atualizar(c, "update avaliacao set restricao_descricao = 'X'")));
        int gravadas = comoApp(org, c -> Banco.recomendar(c, id)
                + atualizar(c, concluir + ", restricao_conhecida = 'SIM', restricao_descricao = 'Contrato'"));
        assertThat(gravadas).isEqualTo(2);
    }

    /** T11 e RN05 no banco: revisão e pré-requisito só são acrescentados, também pelo dono. */
    @ParameterizedTest
    @ValueSource(strings = {
        "update revisao set decisao = 'DIVERGE', estrategia_alternativa = 'REHOST', motivo = 'X'", "delete from revisao",
        "update pre_requisito_aprovacao set descricao = 'X'", "delete from pre_requisito_aprovacao"})
    void RN05_revisaoEPreRequisitoSaoSomenteInsercao(String comando) throws SQLException {
        UUID org = Banco.organizacao();
        UUID gestor = Banco.pessoa(org, Perfil.GESTOR).id();
        UUID id = avaliacaoConcluida(org);
        comoApp(org, c -> Banco.preRequisito(c, id, "ANALISE_RESTRICAO", gestor) + Banco.revisar(c, id, 1, gestor));
        assertarNegado(() -> comoApp(org, c -> atualizar(c, comando)));
        assertarNegado(() -> comoDono(org, c -> atualizar(c, comando)));
    }

    @Test
    void RN11_bancoRecusaOAutorComoRevisorOuAnalistaDaRestricao() throws SQLException {
        UUID org = Banco.organizacao();
        UUID autor = Banco.pessoa(org, Perfil.ANALISTA, Perfil.GESTOR).id();
        UUID id = Banco.avaliacaoConcluida(org, Banco.sistema(org, "Sistema"), Banco.modelo(org, true), autor);
        for (Banco.Operacao<Integer> acao : List.<Banco.Operacao<Integer>>of(
                c -> Banco.revisar(c, id, 1, autor), c -> Banco.preRequisito(c, id, "ANALISE_RESTRICAO", autor))) {
            assertarNegado(() -> comoApp(org, acao));
            assertarNegado(() -> comoDono(org, acao));
        }
        // Plano e verificação cabem ao analista, inclusive ao autor.
        int gravados = comoApp(org, c -> Banco.preRequisito(c, id, "PLANO_DESATIVACAO", autor)
                + Banco.preRequisito(c, id, "VERIFICACAO_DEPENDENCIAS", autor));
        assertThat(gravados).isEqualTo(2);
    }

    @Test
    void RN05_bancoExigeAlternativaDiferenteEMotivoNaDivergencia() throws SQLException {
        UUID org = Banco.organizacao();
        UUID gestor = Banco.pessoa(org, Perfil.GESTOR).id();
        UUID id = avaliacaoConcluida(org);
        String inserir = "insert into revisao (organizacao_id, recomendacao_id, numero, gestor_id, revisada_em, decisao,"
                + " estrategia_alternativa, motivo) select organizacao_id, id, 1, ?, now(), %s from recomendacao"
                + " where avaliacao_id = ?";
        for (String valores : List.of("'DIVERGE', null, 'M'", "'DIVERGE', 'REHOST', null", "'DIVERGE', 'REHOST', ' '",
                "'DIVERGE', 'RETAIN', 'M'", "'DIVERGE', 'REBUILD', 'M'", "'CONFIRMA', 'REHOST', 'M'",
                "'TALVEZ', null, null")) {
            assertarErro("23514", () -> comoApp(org, c -> atualizar(c, inserir.formatted(valores), gestor, id)));
        }
        int gravadas = comoApp(org, c -> atualizar(c, inserir.formatted("'DIVERGE', 'REHOST', 'M'"), gestor, id));
        assertThat(gravadas).isEqualTo(1);
        assertarErro("23505", () -> comoApp(org, c -> Banco.revisar(c, id, 1, gestor)));
    }

    @Test
    void T10_revisaoEPreRequisitoNaoCruzamOrganizacoes() throws SQLException {
        UUID org = Banco.organizacao();
        UUID outra = Banco.organizacao();
        UUID id = avaliacaoConcluida(org);
        UUID gestor = Banco.pessoa(org, Perfil.GESTOR).id();
        UUID gestorAlheio = Banco.pessoa(outra, Perfil.GESTOR).id();
        assertarErro("23503", () -> comoApp(org, c -> Banco.revisar(c, id, 1, gestorAlheio)));
        assertarErro("23503", () -> comoApp(org, c -> Banco.preRequisito(c, id, "PLANO_DESATIVACAO", gestorAlheio)));
        UUID recomendacao = UUID.fromString(
                Banco.consultarComoApp(org, "select id from recomendacao where avaliacao_id = ?", id).getFirst());
        String revisar = "insert into revisao (organizacao_id, recomendacao_id, numero, gestor_id, decisao, revisada_em)"
                + " values (?, ?, 1, ?, 'CONFIRMA', now())";
        assertarErro("23503", () -> comoApp(outra, c -> atualizar(c, revisar, outra, recomendacao, gestorAlheio)));
        assertarNegado(() -> comoApp(outra, c -> atualizar(c, revisar, org, recomendacao, gestor)));
        String registrar = "insert into pre_requisito_aprovacao (organizacao_id, avaliacao_id, tipo, descricao,"
                + " responsavel_id, registrado_em) values (?, ?, 'PLANO_DESATIVACAO', 'X', ?, now())";
        assertarErro("23503", () -> comoApp(outra, c -> atualizar(c, registrar, outra, id, gestorAlheio)));
        assertarNegado(() -> comoApp(outra, c -> atualizar(c, registrar, org, id, gestor)));
    }

    @Test
    void RF12_preRequisitoExigeAvaliacaoConcluida() throws SQLException {
        UUID org = Banco.organizacao();
        UUID autor = Banco.pessoa(org, Perfil.ANALISTA).id();
        UUID id = Banco.avaliacao(org, Banco.sistema(org, "Sistema"), Banco.modelo(org, true), autor);
        assertarNegado(() -> comoApp(org, c -> Banco.preRequisito(c, id, "PLANO_DESATIVACAO", autor)));
    }

    private static UUID avaliacaoConcluida(UUID org) throws SQLException {
        return Banco.avaliacaoConcluida(org, Banco.sistema(org, "Avaliado"), Banco.modelo(org, true),
                Banco.pessoa(org, Perfil.ANALISTA).id());
    }

    private static int inserirToken(UUID org, UUID usuario) throws SQLException {
        return comoApp(org, c -> atualizar(c, """
                insert into token_redefinicao
                    (id, organizacao_id, usuario_id, finalidade, token_hash, criado_em, expira_em)
                values (gen_random_uuid(), ?, ?, 'CONVITE', sha256(?::text::bytea), now(), now() + interval '1 hour')
                """, org, usuario, UUID.randomUUID().toString()));
    }

    private static void assertarErro(String estado, Callable<?> acao) {
        assertThatThrownBy(acao::call).isInstanceOfSatisfying(SQLException.class,
                e -> assertThat(e.getSQLState()).isEqualTo(estado));
    }

    private static void assertarNegado(Callable<?> acao) {
        assertarErro(SEM_PERMISSAO, acao);
    }
}
