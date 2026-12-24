package br.unirio.cloudpath.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.PATCH;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import br.unirio.cloudpath.shared.seguranca.Perfil;
import br.unirio.cloudpath.suporte.Banco;
import br.unirio.cloudpath.suporte.TesteDeApi;
import jakarta.servlet.http.Cookie;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** RF02 a RF05, RN09, T15 e T17. Permissões e acesso cruzado ficam em AutorizacaoRotasTest. */
class InventarioTest extends TesteDeApi {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String MINIMO = "\"ambiente\":\"PRODUCAO\",\"criticidade\":\"ALTA\"";
    /** Campos obrigatórios de uma dependência, exceto o destino. */
    private static final String VINCULO = "\"tipo\":\"API\",\"criticidade\":\"ALTA\",\"descricao\":\"D\"";

    private UUID org;
    private Cookie acesso;

    @BeforeEach
    void preparar() throws Exception {
        org = Banco.organizacao();
        acesso = entrar(Banco.pessoa(org, Perfil.ANALISTA)).acesso();
    }

    @Test
    void RF02_cadastraConsultaEEdita() throws Exception {
        // A organização do corpo é ignorada: vale a da sessão.
        var criado = json(201, enviar(POST, "/api/sistemas", """
                {"nome":"  Folha ","descricao":" Linha 1\\nLinha 2 ","arquitetura":"Monolítica",
                 "ambiente":"HOMOLOGACAO","criticidade":"CRITICA","organizacaoId":"%s"}
                """.formatted(Banco.organizacao()), acesso));
        assertThat(criado.get("nome").asString()).isEqualTo("Folha");
        assertThat(criado.get("descricao").asString()).isEqualTo("Linha 1\nLinha 2");
        assertThat(criado.get("criticidade").asString()).isEqualTo("CRITICA");
        assertThat(criado.get("situacao").asString()).isEqualTo("SEM_AVALIACAO");
        String rota = "/api/sistemas/" + criado.get("id").asString();
        assertThat(ler(rota)).isEqualTo(criado);
        assertThat(Banco.consultarComoApp(org, "select organizacao_id from sistema")).containsExactly(org.toString());

        var alterado = json(200, enviar(PATCH, rota,
                "{\"versao\":0,\"nome\":\"Folha nova\",\"arquitetura\":\"\",\"criticidade\":\"BAIXA\"}", acesso));
        assertThat(alterado.get("versao").asLong()).isEqualTo(1);
        assertThat(alterado.get("nome").asString()).isEqualTo("Folha nova");
        assertThat(alterado.get("arquitetura").isNull()).isTrue();
        assertThat(alterado.get("descricao").asString()).isEqualTo("Linha 1\nLinha 2");
        assertThat(alterado.get("ambiente").asString()).isEqualTo("HOMOLOGACAO");
        assertThat(ler(rota)).isEqualTo(alterado);

        // Repetir os mesmos dados não gera versão nem auditoria.
        json(200, enviar(PATCH, rota, "{\"versao\":1,\"nome\":\" Folha nova \"}", acesso));
        assertThat(ler(rota).get("versao").asLong()).isEqualTo(1);
        assertThat(Banco.acoesAuditadas(org)).containsExactly("LOGIN_REALIZADO", "SISTEMA_CRIADO", "SISTEMA_ALTERADO");
    }

    @Test
    void RF02_validaCamposNoBackend() throws Exception {
        var r = enviar(POST, "/api/sistemas", "{\"nome\":\" \"}", acesso);
        assertThat(r.getStatus()).isEqualTo(400);
        assertThat(r.getContentAsString())
                .contains("\"campo\":\"nome\"", "\"campo\":\"descricao\"", "\"campo\":\"ambiente\"",
                        "\"campo\":\"criticidade\"");
        for (String campos : List.of(
                "\"descricao\":\"D\",\"nome\":\"" + "x".repeat(161) + "\"", "\"descricao\":\"D\",\"nome\":\"a\\nb\"",
                "\"descricao\":\"D\",\"nome\":\"a\\u0000b\"", "\"nome\":\"A\",\"descricao\":\" \\n\\t \"",
                "\"nome\":\"A\",\"descricao\":\"a\\u0000b\"", "\"nome\":\"A\",\"descricao\":\"" + "x".repeat(2001) + "\"",
                "\"nome\":\"A\",\"descricao\":\"D\",\"arquitetura\":\"" + "x".repeat(501) + "\"")) {
            assertThat(enviar(POST, "/api/sistemas", "{" + campos + "," + MINIMO + "}", acesso).getStatus())
                    .as(campos).isEqualTo(400);
        }
        for (String campos : List.of("\"ambiente\":\"NUVEM\",\"criticidade\":\"ALTA\"",
                "\"ambiente\":\"PRODUCAO\",\"criticidade\":\"URGENTE\"")) {
            assertThat(enviar(POST, "/api/sistemas", "{\"nome\":\"A\",\"descricao\":\"D\"," + campos + "}", acesso)
                    .getStatus()).as(campos).isEqualTo(400);
        }
        String rota = "/api/sistemas/" + Banco.sistema(org, "S");
        assertThat(enviar(PATCH, rota, "{\"nome\":\"Sem versão\"}", acesso).getStatus()).isEqualTo(400);
        assertThat(enviar(PATCH, rota, "{\"versao\":0,\"nome\":\"\"}", acesso).getStatus()).isEqualTo(400);
        assertThat(enviar(PATCH, rota, "{\"versao\":0,\"descricao\":\" \"}", acesso).getStatus()).isEqualTo(400);
        assertThat(enviar(DELETE, rota, "", acesso).getStatus()).isEqualTo(400);
        for (String consulta : List.of("ambiente=NUVEM", "nome=%00", "size=101", "page=-1", "nome=" + "x".repeat(161))) {
            assertThat(status("/api/sistemas?" + consulta)).as(consulta).isEqualTo(400);
        }
    }

    @Test
    void T17_edicaoConcorrenteDoMesmoAtivoRetorna409() throws Exception {
        String rota = "/api/sistemas/" + Banco.sistema(org, "Sistema");
        assertThat(simultaneos(
                () -> enviar(PATCH, rota, "{\"versao\":0,\"nome\":\"Primeira\"}", acesso),
                () -> enviar(PATCH, rota, "{\"versao\":0,\"nome\":\"Segunda\"}", acesso)))
                .containsExactlyInAnyOrder(200, 409);
        String vencedora = ler(rota).get("nome").asString();
        recusado(409, "CONFLITO_DE_VERSAO", enviar(PATCH, rota, "{\"versao\":0,\"nome\":\"Terceira\"}", acesso));
        recusado(409, "CONFLITO_DE_VERSAO", enviar(DELETE, rota + "?versao=0", "", acesso));
        assertThat(ler(rota).get("nome").asString()).isEqualTo(vencedora);
    }

    @Test
    void RF05_filtraPorNomeAmbienteCriticidadeESituacao() throws Exception {
        criar("Gestão de Matrículas", "HOMOLOGACAO", "ALTA");
        criar("GESTAO financeira", "PRODUCAO", "ALTA");
        criar("Álbum 100%", "PRODUCAO", "CRITICA");
        criar("zeta_1", "DESENVOLVIMENTO", "MEDIA");
        Banco.sistema(Banco.organizacao(), "Gestão alheia");

        assertThat(nomes("")).containsExactly("Álbum 100%", "Gestão de Matrículas", "GESTAO financeira", "zeta_1");
        assertThat(nomes("nome=gestão")).containsExactly("Gestão de Matrículas", "GESTAO financeira");
        assertThat(nomes("nome= MATRICULAS ")).containsExactly("Gestão de Matrículas");
        // Curingas de LIKE são texto comum.
        assertThat(nomes("nome=%")).containsExactly("Álbum 100%");
        assertThat(nomes("nome=_")).containsExactly("zeta_1");
        assertThat(nomes("nome='")).isEmpty();
        assertThat(nomes("ambiente=PRODUCAO")).containsExactly("Álbum 100%", "GESTAO financeira");
        assertThat(nomes("ambiente=DESENVOLVIMENTO")).containsExactly("zeta_1");
        assertThat(nomes("criticidade=CRITICA")).containsExactly("Álbum 100%");
        assertThat(nomes("ambiente=PRODUCAO&criticidade=ALTA&nome=gest")).containsExactly("GESTAO financeira");
        assertThat(nomes("situacao=SEM_AVALIACAO")).hasSize(4);
        for (String situacao : List.of("EM_RASCUNHO", "AGUARDANDO_REVISAO", "REVISADA")) {
            assertThat(nomes("situacao=" + situacao)).as(situacao).isEmpty();
        }
    }

    @Test
    void RF05_pagina() throws Exception {
        for (int i = 1; i <= 5; i++) {
            Banco.sistema(org, "Sistema " + i);
        }
        var pagina = ler("/api/sistemas?page=1&size=2");
        assertThat(pagina.get("itens").valueStream().map(s -> s.get("nome").asString()))
                .containsExactly("Sistema 3", "Sistema 4");
        assertThat(pagina.get("totalItens").asInt()).isEqualTo(5);
        assertThat(pagina.get("totalPaginas").asInt()).isEqualTo(3);
        assertThat(ler("/api/sistemas?page=9").get("itens").isEmpty()).isTrue();
    }

    @Test
    void RF03_variasTecnologiasComVersaoEEvidencia() throws Exception {
        String rota = "/api/sistemas/" + Banco.sistema(org, "Sistema") + "/tecnologias";
        var java = json(201, enviar(POST, rota,
                "{\"tipo\":\" linguagem \",\"nome\":\" Java \",\"versaoTecnologia\":\"8u202\",\"evidencia\":\"Manual, p. 3\"}", acesso));
        json(201, enviar(POST, rota, "{\"tipo\":\"Banco de dados\",\"nome\":\"Oracle\",\"versaoTecnologia\":\" \"}", acesso));
        var itens = ler(rota).get("itens");
        assertThat(itens.valueStream().map(t -> t.get("nome").asString())).containsExactly("Oracle", "Java");
        assertThat(java.get("tipo").asString()).isEqualTo("linguagem");
        assertThat(itens.get(0).get("versaoTecnologia").isNull()).isTrue();
        assertThat(itens.get(1)).isEqualTo(java);

        String item = rota + "/" + java.get("id").asString();
        var alterada = json(200, enviar(PATCH, item, "{\"versao\":0,\"versaoTecnologia\":\"21\",\"evidencia\":\"\"}", acesso));
        assertThat(alterada.get("versaoTecnologia").asString()).isEqualTo("21");
        assertThat(alterada.get("evidencia").isNull()).isTrue();
        assertThat(alterada.get("nome").asString()).isEqualTo("Java");
        recusado(409, "CONFLITO_DE_VERSAO", enviar(PATCH, item, "{\"versao\":0,\"nome\":\"X\"}", acesso));
        recusado(409, "CONFLITO_DE_VERSAO", enviar(DELETE, item + "?versao=0", "", acesso));
        assertThat(enviar(DELETE, item + "?versao=1", "", acesso).getStatus()).isEqualTo(204);
        recusado(404, "NAO_ENCONTRADO", enviar(DELETE, item + "?versao=1", "", acesso));
        assertThat(ler(rota).get("totalItens").asInt()).isEqualTo(1);
        for (String corpo : List.of("{\"nome\":\"Sem tipo\"}", "{\"nome\":\"A\",\"tipo\":\" \"}", "{\"tipo\":\"Sem nome\"}",
                "{\"nome\":\"A\",\"tipo\":\"" + "x".repeat(81) + "\"}")) {
            assertThat(enviar(POST, rota, corpo, acesso).getStatus()).as(corpo).isEqualTo(400);
        }
        assertThat(Banco.acoesAuditadas(org)).containsExactly("LOGIN_REALIZADO", "TECNOLOGIA_ADICIONADA",
                "TECNOLOGIA_ADICIONADA", "TECNOLOGIA_ALTERADA", "TECNOLOGIA_REMOVIDA");
    }

    @Test
    void RF04_dependenciaInternaEExterna() throws Exception {
        UUID origem = Banco.sistema(org, "Origem");
        UUID destino = Banco.sistema(org, "Destino");
        String rota = "/api/sistemas/" + origem + "/dependencias";
        var interna = json(201, enviar(POST, rota, "{\"destinoId\":\"" + destino
                + "\",\"tipo\":\"API\",\"criticidade\":\"ALTA\",\"descricao\":\"Consulta de saldo\"}", acesso));
        assertThat(interna.at("/origem/nome").asString()).isEqualTo("Origem");
        assertThat(interna.at("/destino/nome").asString()).isEqualTo("Destino");
        assertThat(interna.get("nomeExterno").isNull()).isTrue();
        var externa = json(201, enviar(POST, rota,
                "{\"nomeExterno\":\"Receita\",\"tipo\":\" Troca de arquivos \",\"criticidade\":\"CRITICA\",\"descricao\":\"D\"}", acesso));
        assertThat(externa.get("tipo").asString()).isEqualTo("Troca de arquivos");
        assertThat(ler(rota).get("itens").valueStream()).containsExactly(interna, externa);

        String entrada = "/api/sistemas/" + destino + "/dependencias?sentido=ENTRADA";
        assertThat(ler(entrada).get("itens").valueStream()).containsExactly(interna);
        assertThat(ler("/api/sistemas/" + destino + "/dependencias").get("itens").isEmpty()).isTrue();

        // Trocar o destino substitui o anterior; os demais campos permanecem.
        String item = rota + "/" + interna.get("id").asString();
        json(200, enviar(PATCH, item, "{\"versao\":0,\"destinoId\":\"" + destino + "\"}", acesso));
        var trocada = json(200, enviar(PATCH, item, "{\"versao\":0,\"nomeExterno\":\"Banco X\"}", acesso));
        assertThat(trocada.get("versao").asLong()).isEqualTo(1);
        assertThat(trocada.get("destino").isNull()).isTrue();
        assertThat(trocada.get("descricao").asString()).isEqualTo("Consulta de saldo");
        assertThat(ler(entrada).get("itens").isEmpty()).isTrue();
        var devolta = json(200, enviar(PATCH, item, "{\"versao\":1,\"destinoId\":\"" + destino + "\"}", acesso));
        assertThat(devolta.get("nomeExterno").isNull()).isTrue();
        recusado(409, "CONFLITO_DE_VERSAO", enviar(PATCH, item, "{\"versao\":0,\"criticidade\":\"BAIXA\"}", acesso));
        assertThat(enviar(DELETE, item + "?versao=2", "", acesso).getStatus()).isEqualTo(204);
        assertThat(Banco.acoesAuditadas(org)).containsExactly("LOGIN_REALIZADO", "DEPENDENCIA_ADICIONADA",
                "DEPENDENCIA_ADICIONADA", "DEPENDENCIA_ALTERADA", "DEPENDENCIA_ALTERADA", "DEPENDENCIA_REMOVIDA");
    }

    @Test
    void RF04_exigeUmUnicoDestinoDiferenteDaOrigem() throws Exception {
        UUID origem = Banco.sistema(org, "Origem");
        UUID destino = Banco.sistema(org, "Destino");
        String rota = "/api/sistemas/" + origem + "/dependencias";
        String item = rota + "/" + Banco.dependencia(org, origem, null);
        for (String alvo : List.of(
                "\"nomeExterno\":\" \"", "\"destinoId\":\"" + destino + "\",\"nomeExterno\":\"X\"",
                "\"destinoId\":\"" + origem + "\"")) {
            var novo = enviar(POST, rota, "{" + alvo + "," + VINCULO + "}", acesso);
            recusado(400, "DADOS_INVALIDOS", novo);
            assertThat(novo.getContentAsString()).contains("\"campo\":\"destinoId\"");
            recusado(400, "DADOS_INVALIDOS", enviar(PATCH, item, "{\"versao\":0," + alvo + "}", acesso));
        }
        recusado(400, "DADOS_INVALIDOS", enviar(POST, rota, "{" + VINCULO + "}", acesso));
    }

    @Test
    void RF04_exigeTipoCriticidadeEDescricao() throws Exception {
        UUID origem = Banco.sistema(org, "Origem");
        String rota = "/api/sistemas/" + origem + "/dependencias";
        assertThat(enviar(POST, rota, "{\"nomeExterno\":\"X\"}", acesso).getContentAsString())
                .contains("\"campo\":\"tipo\"", "\"campo\":\"criticidade\"", "\"campo\":\"descricao\"");
        String item = rota + "/" + Banco.dependencia(org, origem, null);
        for (String campo : List.of("\"descricao\":\"\"", "\"descricao\":\" \\n \"", "\"tipo\":\" \"",
                "\"tipo\":\"" + "x".repeat(81) + "\"", "\"descricao\":\"" + "x".repeat(1001) + "\"")) {
            recusado(400, "DADOS_INVALIDOS", enviar(PATCH, item, "{\"versao\":0," + campo + "}", acesso));
        }
        assertThat(ler(rota).at("/itens/0/versao").asLong()).isZero();
    }

    @Test
    void T15_destinoDeOutraOrganizacaoERecusadoComoInexistente() throws Exception {
        UUID origem = Banco.sistema(org, "Origem");
        UUID alheio = Banco.sistema(Banco.organizacao(), "Alheio");
        String rota = "/api/sistemas/" + origem + "/dependencias";
        String item = rota + "/" + Banco.dependencia(org, origem, null);
        String corpo = "{\"destinoId\":\"%s\"," + VINCULO + "}";
        String alteracao = "{\"versao\":0,\"destinoId\":\"%s\"}";
        var criacao = enviar(POST, rota, corpo.formatted(alheio), acesso);
        recusado(404, "NAO_ENCONTRADO", criacao);
        assertThat(semCorrelacao(criacao))
                .isEqualTo(semCorrelacao(enviar(POST, rota, corpo.formatted(UUID.randomUUID()), acesso)));
        recusado(404, "NAO_ENCONTRADO", enviar(PATCH, item, alteracao.formatted(alheio), acesso));
        assertThat(Banco.consultarComoApp(org, "select count(*) from dependencia where destino_id is not null"))
                .containsExactly("0");
    }

    @Test
    void exclusaoELogicaEOcultaOSistema() throws Exception {
        UUID id = Banco.sistema(org, "Antigo");
        UUID tecnologia = Banco.tecnologia(org, id);
        String rota = "/api/sistemas/" + id;
        assertThat(enviar(DELETE, rota + "?versao=0", "", acesso).getStatus()).isEqualTo(204);
        assertThat(nomes("")).isEmpty();
        assertThat(status(rota)).isEqualTo(404);
        assertThat(status(rota + "/tecnologias")).isEqualTo(404);
        assertThat(status(rota + "/dependencias")).isEqualTo(404);
        recusado(404, "NAO_ENCONTRADO", enviar(PATCH, rota, "{\"versao\":1,\"nome\":\"X\"}", acesso));
        recusado(404, "NAO_ENCONTRADO", enviar(DELETE, rota + "?versao=1", "", acesso));
        recusado(404, "NAO_ENCONTRADO",
                enviar(DELETE, rota + "/tecnologias/" + tecnologia + "?versao=0", "", acesso));
        recusado(404, "NAO_ENCONTRADO", enviar(POST, "/api/sistemas/" + Banco.sistema(org, "Outro") + "/dependencias",
                "{\"destinoId\":\"" + id + "\"," + VINCULO + "}", acesso));
        assertThat(Banco.consultarComoApp(org, "select nome from sistema where excluido_em is not null"))
                .containsExactly("Antigo");
        assertThat(Banco.consultarComoApp(org, "select count(*) from tecnologia_sistema")).containsExactly("1");
        assertThat(Banco.acoesAuditadas(org)).containsExactly("LOGIN_REALIZADO", "SISTEMA_EXCLUIDO");
    }

    @Test
    void sistemaDoQualOutroDependeNaoPodeSerExcluido() throws Exception {
        UUID destino = Banco.sistema(org, "Destino");
        UUID zeta = Banco.sistema(org, "Zeta");
        UUID agua = Banco.sistema(org, "Água");
        UUID antigo = Banco.sistema(org, "Antigo");
        Banco.sistema(org, "Sem vínculo");
        // Dois vínculos do mesmo sistema contam uma vez; origem excluída e serviço externo não contam.
        for (UUID origem : List.of(zeta, zeta, agua, antigo)) {
            Banco.dependencia(org, origem, destino);
        }
        Banco.dependencia(org, destino, null);
        assertThat(excluir(antigo).getStatus()).isEqualTo(204);

        var recusa = excluir(destino);
        recusado(409, "SISTEMA_EM_USO", recusa);
        assertThat(json(409, recusa).get("dependentes")).isEqualTo(JSON.readTree(
                "[{\"id\":\"%s\",\"nome\":\"Água\"},{\"id\":\"%s\",\"nome\":\"Zeta\"}]".formatted(agua, zeta)));
        assertThat(status("/api/sistemas/" + destino)).isEqualTo(200);

        // As dependências da origem excluída somem com ela, mas continuam gravadas.
        assertThat(excluir(zeta).getStatus()).isEqualTo(204);
        assertThat(excluir(agua).getStatus()).isEqualTo(204);
        assertThat(status("/api/sistemas/" + zeta + "/dependencias")).isEqualTo(404);
        assertThat(ler("/api/sistemas/" + destino + "/dependencias?sentido=ENTRADA").get("itens").isEmpty()).isTrue();
        assertThat(excluir(destino).getStatus()).isEqualTo(204);
        assertThat(Banco.consultarComoApp(org, "select count(*) from dependencia")).containsExactly("5");
    }

    @Test
    void exclusaoEVinculoSimultaneosNaoDeixamDependenciaParaSistemaExcluido() throws Exception {
        UUID origem = Banco.sistema(org, "Origem");
        for (int i = 0; i < 20; i++) {
            UUID destino = Banco.sistema(org, "Destino " + i);
            simultaneos(
                    () -> enviar(DELETE, "/api/sistemas/" + destino + "?versao=0", "", acesso),
                    () -> enviar(POST, "/api/sistemas/" + origem + "/dependencias", "{\"destinoId\":\"" + destino
                            + "\"," + VINCULO + "}", acesso));
        }
        assertThat(Banco.consultarComoApp(org, """
                select count(*) from dependencia d join sistema s on s.id = d.destino_id where s.excluido_em is not null
                """)).containsExactly("0");
        // Cada par tem exatamente um vencedor.
        assertThat(Banco.consultarComoApp(org, """
                select (select count(*) from dependencia) + (select count(*) from sistema where excluido_em is not null)
                """)).containsExactly("20");
    }

    private MockHttpServletResponse excluir(UUID sistema) throws Exception {
        return enviar(DELETE, "/api/sistemas/" + sistema + "?versao=0", "", acesso);
    }

    private void criar(String nome, String ambiente, String criticidade) throws Exception {
        json(201, enviar(POST, "/api/sistemas", "{\"nome\":\"" + nome + "\",\"descricao\":\"D\",\"ambiente\":\"" + ambiente
                + "\",\"criticidade\":\"" + criticidade + "\"}", acesso));
    }

    private List<String> nomes(String consulta) throws Exception {
        var req = get("/api/sistemas").cookie(acesso);
        for (String par : consulta.isEmpty() ? new String[0] : consulta.split("&")) {
            req.param(par.substring(0, par.indexOf('=')), par.substring(par.indexOf('=') + 1));
        }
        return json(200, mvc.perform(req).andReturn().getResponse())
                .get("itens").valueStream().map(s -> s.get("nome").asString()).toList();
    }

    private JsonNode ler(String rota) throws Exception {
        return json(200, mvc.perform(get(rota).cookie(acesso)).andReturn().getResponse());
    }

    private int status(String rota) throws Exception {
        return mvc.perform(get(java.net.URI.create(rota)).cookie(acesso)).andReturn().getResponse().getStatus();
    }

    private static List<Integer> simultaneos(
            Callable<MockHttpServletResponse> uma, Callable<MockHttpServletResponse> outra) throws Exception {
        try (var executor = Executors.newFixedThreadPool(2)) {
            var codigos = new ArrayList<Integer>();
            for (var futuro : executor.invokeAll(List.of(uma, outra))) {
                codigos.add(futuro.get().getStatus());
            }
            return codigos;
        }
    }

    private static JsonNode json(int esperado, MockHttpServletResponse r) throws Exception {
        assertThat(r.getStatus()).as(r.getContentAsString()).isEqualTo(esperado);
        return JSON.readTree(r.getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static void recusado(int status, String codigo, MockHttpServletResponse r) throws Exception {
        assertThat(r.getStatus()).as(r.getContentAsString()).isEqualTo(status);
        assertThat(r.getContentAsString()).contains("\"codigo\":\"" + codigo + "\"");
    }
}
