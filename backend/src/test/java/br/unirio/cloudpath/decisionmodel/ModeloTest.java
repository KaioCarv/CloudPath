package br.unirio.cloudpath.decisionmodel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.http.HttpMethod.PATCH;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import br.unirio.cloudpath.decisionmodel.application.MotorDecisaoService;
import br.unirio.cloudpath.decisionmodel.domain.Resposta;
import br.unirio.cloudpath.decisionmodel.domain.Resultado;
import br.unirio.cloudpath.decisionmodel.domain.TabelaDecisao;
import br.unirio.cloudpath.decisionmodel.domain.TabelaDecisao.LinhaCriterio;
import br.unirio.cloudpath.shared.seguranca.Perfil;
import br.unirio.cloudpath.shared.tenant.ContextoOrganizacao;
import br.unirio.cloudpath.shared.web.RecursoNaoEncontradoException;
import br.unirio.cloudpath.suporte.ArvoreWer;
import br.unirio.cloudpath.suporte.Banco;
import br.unirio.cloudpath.suporte.TesteDeApi;
import jakarta.servlet.http.Cookie;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.JsonNode;

/** RF09, RF14, RN01 e T12 pela API e pelo banco. Permissões e acesso cruzado ficam em AutorizacaoRotasTest. */
class ModeloTest extends TesteDeApi {

    private static final String WER = "/api/modelos/" + ArvoreWer.ID;

    @Autowired
    MotorDecisaoService motor;

    private UUID org;
    private Cookie admin;
    private Cookie analista;

    @BeforeEach
    void preparar() throws Exception {
        org = Banco.organizacao();
        admin = entrar(Banco.pessoa(org, Perfil.ADMINISTRADOR)).acesso();
        analista = entrar(Banco.pessoa(org, Perfil.ANALISTA)).acesso();
    }

    @Test
    void RF14_werCarregadoNoBancoEIgualATabelaDoPdf() throws Exception {
        var wer = ler(WER, analista);
        assertThat(wer.get("identificador").asString()).isEqualTo("WER-2025-v1");
        assertThat(wer.get("global").asBoolean()).isTrue();
        assertThat(wer.get("status").asString()).isEqualTo("PUBLICADO");
        assertThat(wer.get("base").isNull()).isTrue();
        assertThat(arvore(wer)).isEqualTo(ArvoreWer.TABELA);
        assertThat(identificadores("", analista)).containsExactly("WER-2025-v1");
    }

    @Test
    void RF09_motorPercorreOs16CaminhosDoModeloGravado() {
        for (String caminho : ArvoreWer.CAMINHOS) {
            var r = executar(org, ArvoreWer.ID, ArvoreWer.respostas(caminho));
            assertThat(r.estrategia()).as(caminho).hasToString(ArvoreWer.estrategia(caminho));
        }
        assertThat(executar(org, ArvoreWer.ID, Map.of("DC5", Resposta.DESCONHECIDO)).proximo()).isEqualTo("DC5");
    }

    @Test
    void RN01_soModeloPublicadoEVisivelExecuta() throws Exception {
        UUID rascunho = Banco.modelo(org, false);
        UUID alheio = Banco.modelo(Banco.organizacao(), true);
        for (UUID id : List.of(rascunho, alheio, UUID.randomUUID())) {
            assertThatThrownBy(() -> executar(org, id, Map.of())).isInstanceOf(RecursoNaoEncontradoException.class);
        }
        assertThat(executar(org, Banco.modelo(org, true), Map.of("DC1", Resposta.NAO)).estrategia())
                .hasToString("RETIRE");
    }

    @Test
    void RF14_criaEditaEPublicaUmaVersaoDaOrganizacao() throws Exception {
        // A organização e o status do corpo são ignorados.
        var criado = json(201, enviar(POST, "/api/modelos", """
                {"identificador":"WER-2025-v2","descricao":" Ajuste em DC6 ","modeloBaseId":"%s",
                 "organizacaoId":"%s","status":"PUBLICADO"}
                """.formatted(ArvoreWer.ID, Banco.organizacao()), admin));
        assertThat(criado.get("descricao").asString()).isEqualTo("Ajuste em DC6");
        assertThat(criado.get("status").asString()).isEqualTo("RASCUNHO");
        assertThat(criado.get("global").asBoolean()).isFalse();
        assertThat(criado.get("base").get("identificador").asString()).isEqualTo("WER-2025-v1");
        assertThat(arvore(criado)).isEqualTo(ArvoreWer.TABELA);
        String rota = "/api/modelos/" + criado.get("id").asString();
        assertThat(ler(rota, admin)).isEqualTo(criado);

        // Troca o destino de uma resposta, sem mexer no restante.
        var trocada = new TabelaDecisao("DC5", ArvoreWer.TABELA.criterios().stream().map(c -> c.codigo().equals("DC10")
                ? new LinhaCriterio("DC10", c.dimensao(), "Pergunta nova?", c.sim(), "RETIRE") : c).toList());
        var alterado = json(200, enviar(PATCH, rota, "{\"versao\":0,\"arvore\":" + JSON.writeValueAsString(trocada) + "}", admin));
        assertThat(alterado.get("versao").asLong()).isEqualTo(1);
        assertThat(alterado.get("descricao").asString()).isEqualTo("Ajuste em DC6");
        assertThat(arvore(alterado)).isEqualTo(trocada);
        assertThat(ler(rota, admin)).isEqualTo(alterado);
        var validacao = json(200, enviar(POST, rota + "/validar", "", admin));
        assertThat(validacao.get("valido").asBoolean()).isTrue();
        assertThat(validacao.get("problemas")).isEmpty();

        // Repetir os mesmos dados, em outra ordem, não gera versão nem auditoria.
        var outraOrdem = new TabelaDecisao("DC5", trocada.criterios().reversed());
        json(200, enviar(PATCH, rota, "{\"versao\":1,\"identificador\":\"WER-2025-v2\",\"arvore\":"
                + JSON.writeValueAsString(outraOrdem) + "}", admin));
        assertThat(ler(rota, admin).get("versao").asLong()).isEqualTo(1);

        var publicado = json(200, enviar(POST, rota + "/publicar", "{\"versao\":1}", admin));
        assertThat(publicado.get("status").asString()).isEqualTo("PUBLICADO");
        assertThat(publicado.get("publicadoEm").isNull()).isFalse();
        assertThat(ler(rota, analista)).isEqualTo(publicado);

        var respostas = Map.of("DC5", Resposta.NAO, "DC7", Resposta.NAO, "DC8", Resposta.NAO, "DC10", Resposta.NAO);
        assertThat(executar(org, UUID.fromString(criado.get("id").asString()), respostas).estrategia())
                .hasToString("RETIRE");
        assertThat(executar(org, ArvoreWer.ID, respostas).estrategia()).hasToString("RETAIN");
        assertThat(Banco.acoesAuditadas(org)).filteredOn(a -> a.startsWith("MODELO"))
                .containsExactly("MODELO_CRIADO", "MODELO_ALTERADO", "MODELO_PUBLICADO");
    }

    @Test
    void RF14_modeloPublicadoOuGlobalNaoMuda() throws Exception {
        for (UUID id : List.of(Banco.modelo(org, true), ArvoreWer.ID)) {
            String rota = "/api/modelos/" + id;
            var antes = ler(rota, admin);
            String versao = "{\"versao\":" + antes.get("versao").asLong();
            recusado(409, "MODELO_PUBLICADO", enviar(PATCH, rota, versao + ",\"descricao\":\"X\"}", admin));
            recusado(409, "MODELO_PUBLICADO", enviar(PATCH, rota,
                    versao + ",\"arvore\":{\"inicial\":null,\"criterios\":[]}}", admin));
            recusado(409, "MODELO_PUBLICADO", enviar(POST, rota + "/publicar", versao + "}", admin));
            assertThat(ler(rota, admin)).isEqualTo(antes);
        }
    }

    static Stream<Arguments> arvoresInvalidas() {
        return Stream.of(
                Arguments.of("CICLO", tabela("DC1", linha("DC1", "DC2", "RETAIN"), linha("DC2", "DC1", "RETIRE"))),
                Arguments.of("NO_INALCANCAVEL",
                        tabela("DC1", linha("DC1", "RETIRE", "RETAIN"), linha("DC2", "RETIRE", "RETAIN"))),
                Arguments.of("TRANSICAO_AUSENTE", tabela("DC1", linha("DC1", "RETIRE", null))),
                Arguments.of("INICIAL_INVALIDO", tabela(null, linha("DC1", "RETIRE", "RETAIN"))),
                Arguments.of("INICIAL_INVALIDO", tabela(null)));
    }

    @ParameterizedTest
    @MethodSource("arvoresInvalidas")
    void T12_rascunhoInvalidoPodeSerSalvoMasNaoPublicado(String tipo, TabelaDecisao invalida) throws Exception {
        String rota = "/api/modelos/" + Banco.modelo(org, false);
        var salvo = json(200, enviar(PATCH, rota, corpo(0, invalida), admin));
        assertThat(arvore(salvo)).isEqualTo(invalida);

        var validacao = json(200, enviar(POST, rota + "/validar", "", admin));
        assertThat(validacao.get("valido").asBoolean()).isFalse();
        assertThat(validacao.get("problemas").toString()).contains("\"tipo\":\"" + tipo + "\"");

        var recusa = json(409, enviar(POST, rota + "/publicar", "{\"versao\":1}", admin));
        assertThat(recusa.get("codigo").asString()).isEqualTo("MODELO_INVALIDO");
        assertThat(recusa.get("problemas")).isEqualTo(validacao.get("problemas"));
        assertThat(ler(rota, admin)).isEqualTo(salvo);
        assertThat(Banco.acoesAuditadas(org)).doesNotContain("MODELO_PUBLICADO");
    }

    @Test
    void T12_destinoInexistenteERecusadoAoSalvar() throws Exception {
        String rota = "/api/modelos/" + Banco.modelo(org, false);
        var antes = ler(rota, admin);
        invalido("arvore.criterios[0].sim", enviar(PATCH, rota, corpo(0, tabela("DC1", linha("DC1", "DC9", null))), admin));
        invalido("arvore.criterios[0].nao", enviar(PATCH, rota, corpo(0, tabela("DC1", linha("DC1", null, "Retain"))), admin));
        invalido("arvore.inicial", enviar(PATCH, rota, corpo(0, tabela("DC2", linha("DC1", null, null))), admin));
        invalido("arvore.criterios[1].codigo", enviar(PATCH, rota,
                corpo(0, tabela("DC1", linha("DC1", null, null), linha("DC1", null, null))), admin));
        assertThat(ler(rota, admin)).isEqualTo(antes);
    }

    @Test
    void RF14_validaCamposNoBackend() throws Exception {
        String base = "\"modeloBaseId\":\"" + ArvoreWer.ID + "\"";
        for (String campos : List.of(
                base, base + ",\"identificador\":\"v2\",\"descricao\":\"D\"",
                base + ",\"identificador\":\"versão\",\"descricao\":\"D\"",
                base + ",\"identificador\":\"a b c\",\"descricao\":\"D\"",
                base + ",\"identificador\":\"" + "x".repeat(61) + "\",\"descricao\":\"D\"",
                base + ",\"identificador\":\"valido\",\"descricao\":\" \"",
                base + ",\"identificador\":\"valido\",\"descricao\":\"" + "x".repeat(2001) + "\"",
                "\"identificador\":\"valido\",\"descricao\":\"D\"")) {
            assertThat(enviar(POST, "/api/modelos", "{" + campos + "}", admin).getStatus()).as(campos).isEqualTo(400);
        }
        String rota = "/api/modelos/" + Banco.modelo(org, false);
        var valida = linha("DC1", null, null);
        for (var ruim : List.of(
                new LinhaCriterio("DC0", "D", "P", null, null), new LinhaCriterio("X1", "D", "P", null, null),
                new LinhaCriterio("DC1", " ", "P", null, null), new LinhaCriterio("DC1", "x".repeat(81), "P", null, null),
                new LinhaCriterio("DC1", "D", null, null, null), new LinhaCriterio("DC1", "D", "a\nb", null, null),
                new LinhaCriterio("DC1", "D", "x".repeat(501), null, null))) {
            assertThat(enviar(PATCH, rota, corpo(0, tabela(null, ruim)), admin).getStatus())
                    .as(ruim.toString()).isEqualTo(400);
        }
        var muitos = new ArrayList<LinhaCriterio>();
        for (int i = 1; i <= 51; i++) {
            muitos.add(linha("DC" + i, null, null));
        }
        assertThat(enviar(PATCH, rota, corpo(0, new TabelaDecisao(null, muitos)), admin).getStatus()).isEqualTo(400);
        json(200, enviar(PATCH, rota, corpo(0, new TabelaDecisao(null, muitos.subList(0, 50))), admin));
        assertThat(enviar(PATCH, rota, "{\"versao\":1,\"arvore\":{\"criterios\":[null]}}", admin).getStatus()).isEqualTo(400);
        assertThat(enviar(PATCH, rota, "{\"arvore\":" + JSON.writeValueAsString(tabela(null, valida)) + "}", admin)
                .getStatus()).isEqualTo(400);
        assertThat(enviar(POST, rota + "/publicar", "{}", admin).getStatus()).isEqualTo(400);
        for (String consulta : List.of("status=X", "size=101", "page=-1")) {
            assertThat(mvc.perform(get("/api/modelos?" + consulta).cookie(admin)).andReturn().getResponse().getStatus())
                    .as(consulta).isEqualTo(400);
        }
    }

    @Test
    void RF14_identificadorNaoSeRepeteNaOrganizacaoNemComOGlobal() throws Exception {
        json(201, criar("Versao-A", ArvoreWer.ID));
        recusado(409, "IDENTIFICADOR_EM_USO", criar("versao-a", ArvoreWer.ID));
        recusado(409, "IDENTIFICADOR_EM_USO", criar("wer-2025-V1", ArvoreWer.ID));
        String rota = "/api/modelos/" + Banco.modelo(org, false);
        recusado(409, "IDENTIFICADOR_EM_USO", enviar(PATCH, rota, "{\"versao\":0,\"identificador\":\"VERSAO-A\"}", admin));
        json(200, enviar(PATCH, rota, "{\"versao\":0,\"identificador\":\"Versao-B\"}", admin));

        var outroAdmin = entrar(Banco.pessoa(Banco.organizacao(), Perfil.ADMINISTRADOR)).acesso();
        json(201, enviar(POST, "/api/modelos", novo("Versao-A", ArvoreWer.ID), outroAdmin));
        assertThat(simultaneos(() -> criar("Disputado", ArvoreWer.ID), () -> criar("disputado", ArvoreWer.ID)))
                .containsExactlyInAnyOrder(201, 409);
    }

    @Test
    void RF14_baseDeveEstarPublicadaEVisivel() throws Exception {
        recusado(404, "NAO_ENCONTRADO", criar("Copia-1", Banco.modelo(org, false)));
        recusado(404, "NAO_ENCONTRADO", criar("Copia-2", Banco.modelo(Banco.organizacao(), true)));
        recusado(404, "NAO_ENCONTRADO", criar("Copia-3", UUID.randomUUID()));
        json(201, criar("Copia-4", Banco.modelo(org, true)));
    }

    @Test
    void RF14_edicaoConcorrenteRetorna409() throws Exception {
        String rota = "/api/modelos/" + Banco.modelo(org, false);
        assertThat(simultaneos(
                () -> enviar(PATCH, rota, "{\"versao\":0,\"descricao\":\"Uma\"}", admin),
                () -> enviar(POST, rota + "/publicar", "{\"versao\":0}", admin)))
                .containsExactlyInAnyOrder(200, 409);
        String outra = "/api/modelos/" + Banco.modelo(org, false);
        json(200, enviar(PATCH, outra, "{\"versao\":0,\"descricao\":\"Uma\"}", admin));
        recusado(409, "CONFLITO_DE_VERSAO", enviar(PATCH, outra, "{\"versao\":0,\"descricao\":\"Outra\"}", admin));
        recusado(409, "CONFLITO_DE_VERSAO", enviar(POST, outra + "/publicar", "{\"versao\":0}", admin));
    }

    @Test
    void RF14_rascunhoSoApareceParaOAdministrador() throws Exception {
        UUID rascunho = Banco.modelo(org, false);
        UUID publicado = Banco.modelo(org, true);
        Banco.modelo(Banco.organizacao(), true);
        assertThat(ler("/api/modelos", admin).get("totalItens").asLong()).isEqualTo(3);
        assertThat(ids("?status=RASCUNHO", admin)).containsExactly(rascunho.toString());
        assertThat(ids("", analista)).containsExactly(publicado.toString(), ArvoreWer.ID.toString());
        assertThat(ids("?status=PUBLICADO", analista)).hasSize(2);
        assertThat(ids("?status=RASCUNHO", analista)).isEmpty();
        assertThat(ids("?size=1&page=1", analista)).containsExactly(ArvoreWer.ID.toString());
        assertThat(ler("/api/modelos?size=1&page=1", analista).get("totalItens").asLong()).isEqualTo(2);
        recusado(404, "NAO_ENCONTRADO",
                mvc.perform(get("/api/modelos/" + rascunho).cookie(analista)).andReturn().getResponse());
    }

    private Resultado executar(UUID organizacao, UUID modelo, Map<String, Resposta> respostas) {
        return ContextoOrganizacao.executarComo(organizacao, () -> motor.carregar(modelo).motor().executar(respostas));
    }

    private MockHttpServletResponse criar(String identificador, UUID base) throws Exception {
        return enviar(POST, "/api/modelos", novo(identificador, base), admin);
    }

    private static String novo(String identificador, UUID base) {
        return "{\"identificador\":\"%s\",\"descricao\":\"D\",\"modeloBaseId\":\"%s\"}".formatted(identificador, base);
    }

    private JsonNode ler(String rota, Cookie cookie) throws Exception {
        return json(200, mvc.perform(get(rota).cookie(cookie)).andReturn().getResponse());
    }

    private List<String> identificadores(String consulta, Cookie cookie) throws Exception {
        return ler("/api/modelos" + consulta, cookie).get("itens").findValuesAsString("identificador");
    }

    private List<String> ids(String consulta, Cookie cookie) throws Exception {
        return ler("/api/modelos" + consulta, cookie).get("itens").findValuesAsString("id");
    }

    private static void invalido(String campo, MockHttpServletResponse r) throws Exception {
        recusado(400, "DADOS_INVALIDOS", r);
        assertThat(r.getContentAsString()).contains("\"campo\":\"" + campo + "\"");
    }

    private static TabelaDecisao arvore(JsonNode modelo) {
        return JSON.treeToValue(modelo.get("arvore"), TabelaDecisao.class);
    }

    private static String corpo(long versao, TabelaDecisao arvore) {
        return "{\"versao\":" + versao + ",\"arvore\":" + JSON.writeValueAsString(arvore) + "}";
    }

    private static TabelaDecisao tabela(String inicial, LinhaCriterio... criterios) {
        return new TabelaDecisao(inicial, List.of(criterios));
    }

    private static LinhaCriterio linha(String codigo, String sim, String nao) {
        return new LinhaCriterio(codigo, "Dimensão", "Pergunta?", sim, nao);
    }
}
