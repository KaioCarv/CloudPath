package br.unirio.cloudpath.assessment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.PATCH;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import br.unirio.cloudpath.shared.seguranca.Perfil;
import br.unirio.cloudpath.suporte.ArvoreWer;
import br.unirio.cloudpath.suporte.Banco;
import br.unirio.cloudpath.suporte.TesteDeApi;
import jakarta.servlet.http.Cookie;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.JsonNode;

/** RF06 a RF08, RF10, RN02 a RN04, T08, T09 e D4. Permissões e acesso cruzado ficam em AutorizacaoRotasTest. */
class AvaliacaoTest extends TesteDeApi {

    private UUID org;
    private Banco.Pessoa autor;
    private Cookie analista;
    private UUID sistema;

    @BeforeEach
    void preparar() throws Exception {
        org = Banco.organizacao();
        autor = Banco.pessoa(org, "Analista sintético", Perfil.ANALISTA);
        analista = entrar(autor).acesso();
        sistema = Banco.sistema(org, "Folha");
    }

    @Test
    void RF06_registraSistemaAutorDataEVersaoDoModelo() throws Exception {
        Banco.tecnologia(org, sistema);
        UUID outro = Banco.sistema(org, "Outro");
        Banco.dependencia(org, sistema, null);
        Banco.dependencia(org, outro, sistema);
        var a = criar();
        assertThat(a.get("sistema").get("id").asString()).isEqualTo(sistema.toString());
        assertThat(a.get("sistema").get("nome").asString()).isEqualTo("Folha");
        assertThat(a.get("modelo").get("identificador").asString()).isEqualTo("WER-2025-v1");
        assertThat(a.get("autor").get("id").asString()).isEqualTo(autor.id().toString());
        assertThat(a.get("autor").get("nome").asString()).isEqualTo("Analista sintético");
        assertThat(a.get("criadaEm").isNull()).isFalse();
        assertThat(a.get("concluidaEm").isNull()).isTrue();
        assertThat(a.get("status").asString()).isEqualTo("RASCUNHO");
        assertThat(a.get("editavel").asBoolean()).isTrue();
        assertThat(a.get("recomendacao").isNull()).isTrue();
        assertThat(a.get("ativo").get("tecnologias").get(0).get("nome").asString()).isEqualTo("Java");
        assertThat(a.get("ativo").get("dependencias").get(0).get("nome").asString()).isEqualTo("Serviço externo");
        assertThat(a.get("ativo").get("dependentes").get(0).get("sistemaId").asString()).isEqualTo(outro.toString());
        pendente(a, "DC5");
        assertThat(ler("/api/avaliacoes/" + id(a))).isEqualTo(a);
        assertThat(Banco.acoesAuditadas(org)).contains("AVALIACAO_CRIADA");
    }

    @Test
    void RN01_modeloNaoPublicadoOuAlheioNaoIniciaAvaliacao() throws Exception {
        for (UUID modelo : List.of(Banco.modelo(org, false), Banco.modelo(Banco.organizacao(), true), UUID.randomUUID())) {
            recusado(404, "NAO_ENCONTRADO", criar(sistema, modelo, analista));
        }
        recusado(400, "DADOS_INVALIDOS",
                enviar(POST, "/api/sistemas/" + sistema + "/avaliacoes", "{}", analista));
        assertThat(Banco.consultarComoApp(org, "select count(*) from avaliacao")).containsExactly("0");
        var propria = json(201, criar(sistema, Banco.modelo(org, true), analista));
        pendente(propria, "DC1");
    }

    /** Exemplo da seção 12 do PDF. */
    @Test
    void RF07_RF10_percorreOCaminhoEConclui() throws Exception {
        var a = criar();
        a = responder(a, "DC5", "SIM", "  Usa contêineres ", "Documento 1");
        pendente(a, "DC2");
        a = responder(a, "DC2", "NAO", null, null);
        pendente(a, "DC12");
        a = responder(a, "DC12", "NAO", null, null);
        var r = a.get("resultado");
        assertThat(r.get("status").asString()).isEqualTo("CONCLUIDA");
        assertThat(r.get("estrategia").asString()).isEqualTo("REPLATFORM");
        assertThat(r.get("modelo").asString()).isEqualTo("WER-2025-v1");
        assertThat(r.get("proximo").isNull()).isTrue();
        assertThat(caminho(a)).containsExactly("DC5:SIM", "DC2:NAO", "DC12:NAO");
        var primeiro = r.get("caminho").get(0);
        assertThat(primeiro.get("dimensao").asString()).isEqualTo("Arquitetura moderna");
        assertThat(primeiro.get("justificativa").asString()).isEqualTo("Usa contêineres");
        assertThat(primeiro.get("evidencia").asString()).isEqualTo("Documento 1");
        assertThat(ler("/api/avaliacoes/" + id(a) + "/proximo")).isEqualTo(r);
        // O caminho completo ainda é rascunho: só a conclusão registra a recomendação.
        assertThat(a.get("status").asString()).isEqualTo("RASCUNHO");
        assertThat(a.get("recomendacao").isNull()).isTrue();

        var c = json(200, concluir(a, analista));
        assertThat(c.get("status").asString()).isEqualTo("CONCLUIDA");
        assertThat(c.get("editavel").asBoolean()).isFalse();
        assertThat(c.get("resultado")).isEqualTo(r);
        assertThat(c.get("concluidaEm")).isEqualTo(c.get("recomendacao").get("criadaEm"));
        assertThat(c.get("recomendacao").get("estrategia").asString()).isEqualTo("REPLATFORM");
        assertThat(c.get("recomendacao").get("justificativa").asString()).isEqualTo(
                "No modelo WER-2025-v1, as respostas DC5 = Sim, DC2 = Não, DC12 = Não levam a Replatform.");
        assertThat(ler("/api/avaliacoes/" + id(a))).isEqualTo(c);
        assertThat(Banco.acoesAuditadas(org).stream().filter(x -> !x.startsWith("LOGIN"))).containsExactly(
                "AVALIACAO_CRIADA", "RESPOSTA_REGISTRADA", "RESPOSTA_REGISTRADA", "RESPOSTA_REGISTRADA",
                "AVALIACAO_CONCLUIDA");

        // RN04: nada mais muda pela API.
        recusado(409, "AVALIACAO_CONCLUIDA", tentar(c, "DC5", "NAO", analista));
        recusado(409, "AVALIACAO_CONCLUIDA", concluir(c, analista));
    }

    @ParameterizedTest
    @ValueSource(strings = {"DC5", "DC2"})
    void T08_desconhecidoDeixaPendenteEImpedeConcluir(String desconhecido) throws Exception {
        var a = criar();
        if (desconhecido.equals("DC2")) {
            a = responder(a, "DC5", "SIM", null, null);
        }
        a = responder(a, desconhecido, "DESCONHECIDO", "Falta consultar a equipe", null);
        pendente(a, desconhecido);
        // DESCONHECIDO fica gravado como resposta própria e nunca como NAO.
        var registro = a.get("resultado").get("proximo").get("registro");
        assertThat(registro.get("valor").asString()).isEqualTo("DESCONHECIDO");
        assertThat(registro.get("invalidada").asBoolean()).isFalse();
        assertThat(registro.get("justificativa").asString()).isEqualTo("Falta consultar a equipe");
        var recusa = json(409, concluir(a, analista));
        assertThat(recusa.get("codigo").asString()).isEqualTo("AVALIACAO_PENDENTE");
        assertThat(recusa.get("proximo").asString()).isEqualTo(desconhecido);
        assertThat(ler("/api/avaliacoes/" + id(a))).isEqualTo(a);
    }

    @Test
    void T09_alterarDc5InvalidaOCaminhoPosterior() throws Exception {
        var a = criar();
        a = responder(a, "DC5", "SIM", null, null);
        a = responder(a, "DC2", "NAO", "Sem acoplamento", "Diagrama");
        a = responder(a, "DC5", "NAO", null, null);
        assertThat(caminho(a)).containsExactly("DC5:NAO");
        pendente(a, "DC7");

        // De volta ao caminho anterior, DC2 é mostrado para conferência, mas precisa ser confirmado.
        a = responder(a, "DC5", "SIM", null, null);
        pendente(a, "DC2");
        assertThat(caminho(a)).containsExactly("DC5:SIM");
        var registro = a.get("resultado").get("proximo").get("registro");
        assertThat(registro.get("invalidada").asBoolean()).isTrue();
        assertThat(registro.get("valor").asString()).isEqualTo("NAO");
        assertThat(registro.get("evidencia").asString()).isEqualTo("Diagrama");
        recusado(409, "AVALIACAO_PENDENTE", concluir(a, analista));
        a = responder(a, "DC2", "NAO", "Sem acoplamento", "Diagrama");
        pendente(a, "DC12");
    }

    @Test
    void RN03_mudarSoOTextoNaoInvalidaERepetirNaoGeraVersao() throws Exception {
        var a = criar();
        a = responder(a, "DC5", "SIM", null, null);
        a = responder(a, "DC2", "NAO", null, null);
        var b = responder(a, "DC5", "SIM", "Texto novo", " ");
        assertThat(caminho(b)).containsExactly("DC5:SIM", "DC2:NAO");
        assertThat(b.get("resultado").get("caminho").get(0).get("justificativa").asString()).isEqualTo("Texto novo");
        assertThat(b.get("resultado").get("caminho").get(0).get("evidencia").isNull()).isTrue();
        assertThat(b.get("versao").asLong()).isEqualTo(a.get("versao").asLong() + 1);
        assertThat(responder(b, "DC5", "SIM", "Texto novo", null)).isEqualTo(b);
    }

    @Test
    void RF07_recusaCriterioForaDoCaminhoOuDoModelo() throws Exception {
        var a = responder(criar(), "DC5", "SIM", null, null);
        recusado(409, "CRITERIO_FORA_DO_CAMINHO", tentar(a, "DC12", "SIM", analista));
        recusado(409, "CRITERIO_FORA_DO_CAMINHO", tentar(a, "DC7", "SIM", analista));
        for (String dc : List.of("DC99", "RETAIN", "dc2")) {
            recusado(404, "NAO_ENCONTRADO", tentar(a, dc, "SIM", analista));
        }
    }

    @Test
    void RF08_validaOsCamposDaResposta() throws Exception {
        var a = criar();
        for (String corpo : List.of(
                "{\"versao\":0}", "{\"valor\":\"SIM\"}",
                "{\"versao\":0,\"valor\":\"SIM\",\"justificativa\":\"" + "x".repeat(2001) + "\"}",
                "{\"versao\":0,\"valor\":\"SIM\",\"evidencia\":\"" + "x".repeat(1001) + "\"}",
                "{\"versao\":0,\"valor\":\"SIM\",\"evidencia\":\"\\u0000\"}")) {
            recusado(400, "DADOS_INVALIDOS", enviar(PUT, rota(a, "DC5"), corpo, analista));
        }
        recusado(400, "REQUISICAO_INVALIDA",
                enviar(PUT, rota(a, "DC5"), "{\"versao\":0,\"valor\":\"TALVEZ\"}", analista));
        String limite = "x".repeat(2000);
        a = responder(a, "DC5", "SIM", limite, "y".repeat(1000));
        assertThat(a.get("resultado").get("caminho").get(0).get("justificativa").asString()).isEqualTo(limite);
    }

    @Test
    void D4_soOAutorAlteraEOsDemaisConsultam() throws Exception {
        var a = responder(criar(), "DC5", "SIM", null, null);
        var colega = entrar(Banco.pessoa(org, Perfil.ANALISTA)).acesso();
        recusado(403, "SOMENTE_O_AUTOR", tentar(a, "DC2", "SIM", colega));
        recusado(403, "SOMENTE_O_AUTOR", concluir(a, colega));
        var gestor = entrar(Banco.pessoa(org, Perfil.GESTOR)).acesso();
        for (Cookie leitor : List.of(colega, gestor)) {
            var visto = json(200, ler("/api/avaliacoes/" + id(a), leitor));
            assertThat(visto.get("editavel").asBoolean()).isFalse();
            assertThat(visto.get("resultado")).isEqualTo(a.get("resultado"));
        }
        assertThat(ler("/api/avaliacoes/" + id(a))).isEqualTo(a);
    }

    @Test
    void RF07_rascunhoERetomadoEmOutraSessao() throws Exception {
        var a = responder(criar(), "DC5", "NAO", "Legado", null);
        var outraSessao = entrar(autor).acesso();
        var retomada = json(200, ler("/api/avaliacoes/" + id(a), outraSessao));
        assertThat(retomada).isEqualTo(a);
        var seguinte = json(200, tentar(retomada, "DC7", "SIM", outraSessao));
        pendente(seguinte, "DC9");
    }

    /** D3: a declaração acompanha a conclusão e não altera o resultado do modelo. */
    @Test
    void D3_conclusaoExigeDeclararSeHaRestricaoConhecida() throws Exception {
        UUID modelo = Banco.modelo(org, true);
        var a = responder(json(201, criar(sistema, modelo, analista)), "DC1", "SIM", null, null);
        assertThat(a.get("restricao").isNull()).isTrue();
        String rota = "/api/avaliacoes/" + id(a) + "/concluir";
        for (String resto : List.of("", ",\"restricaoConhecida\":\"SIM\"",
                ",\"restricaoConhecida\":\"SIM\",\"restricaoDescricao\":\"  \"",
                ",\"restricaoConhecida\":\"NAO\",\"restricaoDescricao\":\"Contrato\"",
                ",\"restricaoConhecida\":\"SIM\",\"restricaoDescricao\":\"" + "x".repeat(2001) + "\"")) {
            recusado(400, "DADOS_INVALIDOS", enviar(POST, rota, "{\"versao\":1" + resto + "}", analista));
        }
        assertThat(ler("/api/avaliacoes/" + id(a))).isEqualTo(a);
        var c = json(200, enviar(POST, rota,
                "{\"versao\":1,\"restricaoConhecida\":\"SIM\",\"restricaoDescricao\":\" Contrato vigente \"}", analista));
        assertThat(c.get("restricao").get("conhecida").asString()).isEqualTo("SIM");
        assertThat(c.get("restricao").get("descricao").asString()).isEqualTo("Contrato vigente");
        assertThat(c.get("resultado")).isEqualTo(a.get("resultado"));
        assertThat(c.get("recomendacao").get("estrategia").asString()).isEqualTo("RETAIN");
    }

    @Test
    void RNF15_gravacoesSimultaneasDaMesmaVersaoNaoSeSobrepoem() throws Exception {
        var a = criar();
        assertThat(simultaneos(() -> tentar(a, "DC5", "SIM", analista), () -> tentar(a, "DC5", "NAO", analista)))
                .containsExactlyInAnyOrder(200, 409);
        recusado(409, "CONFLITO_DE_VERSAO", tentar(a, "DC5", "SIM", analista));
        recusado(409, "CONFLITO_DE_VERSAO", concluir(a, analista));
    }

    @Test
    void RNF05_snapshotERecomendacaoNaoMudamComOInventario() throws Exception {
        UUID modelo = Banco.modelo(org, true);
        var a = json(201, criar(sistema, modelo, analista));
        assertThat(a.get("ativoAlterado").asBoolean()).isFalse();
        json(200, enviar(PATCH, "/api/sistemas/" + sistema, "{\"versao\":0,\"nome\":\"Folha nova\"}", analista));
        Banco.tecnologia(org, sistema);
        var avisada = ler("/api/avaliacoes/" + id(a));
        assertThat(avisada.get("ativoAlterado").asBoolean()).isTrue();
        assertThat(avisada.get("ativo").get("nome").asString()).isEqualTo("Folha");

        // A conclusão guarda os dados do momento em que ocorre.
        var c = json(200, concluir(responder(avisada, "DC1", "SIM", null, null), analista));
        assertThat(c.get("ativo").get("nome").asString()).isEqualTo("Folha nova");
        assertThat(c.get("ativo").get("tecnologias")).hasSize(1);
        assertThat(c.get("ativoAlterado").asBoolean()).isFalse();

        json(200, enviar(PATCH, "/api/sistemas/" + sistema, "{\"versao\":1,\"nome\":\"Outra vez\"}", analista));
        var depois = ler("/api/avaliacoes/" + id(a));
        assertThat(depois.get("ativo")).isEqualTo(c.get("ativo"));
        assertThat(depois.get("resultado")).isEqualTo(c.get("resultado"));
        assertThat(depois.get("ativoAlterado").asBoolean()).isFalse();
    }

    @Test
    void RF06_sistemaExcluidoCongelaORascunhoEPreservaOHistorico() throws Exception {
        UUID modelo = Banco.modelo(org, true);
        var concluida = json(200, concluir(
                responder(json(201, criar(sistema, modelo, analista)), "DC1", "NAO", null, null), analista));
        var rascunho = responder(json(201, criar(sistema, modelo, analista)), "DC1", "SIM", null, null);
        assertThat(enviar(DELETE, "/api/sistemas/" + sistema + "?versao=0", "", analista).getStatus()).isEqualTo(204);
        recusado(404, "NAO_ENCONTRADO", criar(sistema, modelo, analista));
        recusado(404, "NAO_ENCONTRADO", ler("/api/sistemas/" + sistema + "/avaliacoes", analista));
        recusado(409, "SISTEMA_EXCLUIDO", tentar(rascunho, "DC1", "NAO", analista));
        recusado(409, "SISTEMA_EXCLUIDO", concluir(rascunho, analista));
        var visto = ler("/api/avaliacoes/" + id(rascunho));
        assertThat(visto.get("sistema").get("excluido").asBoolean()).isTrue();
        assertThat(visto.get("editavel").asBoolean()).isFalse();
        assertThat(ler("/api/avaliacoes/" + id(concluida)).get("resultado")).isEqualTo(concluida.get("resultado"));
        assertThat(ler("/api/avaliacoes").get("totalItens").asLong()).isEqualTo(2);
    }

    @Test
    void D5_listasESituacaoDoInventario() throws Exception {
        UUID modelo = Banco.modelo(org, true);
        UUID outro = Banco.sistema(org, "Portal");
        Banco.sistema(org, "Sem avaliação");
        var primeira = json(201, criar(sistema, modelo, analista));
        var segunda = json(201, criar(outro, modelo, analista));
        json(200, concluir(responder(primeira, "DC1", "SIM", null, null), analista));

        assertThat(ids(ler("/api/avaliacoes"))).containsExactly(id(segunda), id(primeira));
        assertThat(ids(ler("/api/avaliacoes?status=CONCLUIDA"))).containsExactly(id(primeira));
        assertThat(ids(ler("/api/avaliacoes?status=RASCUNHO"))).containsExactly(id(segunda));
        assertThat(ids(ler("/api/avaliacoes?size=1&page=1"))).containsExactly(id(primeira));
        assertThat(ids(ler("/api/avaliacoes?situacao=AGUARDANDO_REVISAO"))).containsExactly(id(primeira));
        assertThat(ids(ler("/api/avaliacoes?situacao=REVISADA"))).isEmpty();
        assertThat(ids(ler("/api/avaliacoes?sistemaId=" + outro))).containsExactly(id(segunda));
        assertThat(ids(ler("/api/avaliacoes?status=CONCLUIDA&sistemaId=" + outro))).isEmpty();
        assertThat(ler("/api/avaliacoes").get("itens").get(0).get("situacao").asString()).isEqualTo("EM_RASCUNHO");
        assertThat(ids(ler("/api/sistemas/" + sistema + "/avaliacoes"))).containsExactly(id(primeira));
        assertThat(nomes("AGUARDANDO_REVISAO")).containsExactly("Folha");
        assertThat(nomes("EM_RASCUNHO")).containsExactly("Portal");
        assertThat(nomes("SEM_AVALIACAO")).containsExactly("Sem avaliação");
        assertThat(ler("/api/sistemas/" + sistema).get("situacao").asString()).isEqualTo("AGUARDANDO_REVISAO");
        recusado(400, "DADOS_INVALIDOS", ler("/api/avaliacoes?size=101", analista));

        var alheio = entrar(Banco.pessoa(Banco.organizacao(), Perfil.ANALISTA)).acesso();
        assertThat(json(200, ler("/api/avaliacoes", alheio)).get("totalItens").asLong()).isZero();
    }

    private JsonNode criar() throws Exception {
        return json(201, criar(sistema, ArvoreWer.ID, analista));
    }

    private MockHttpServletResponse criar(UUID alvo, UUID modelo, Cookie acesso) throws Exception {
        return enviar(POST, "/api/sistemas/" + alvo + "/avaliacoes", "{\"modeloId\":\"" + modelo + "\"}", acesso);
    }

    private JsonNode responder(JsonNode a, String dc, String valor, String justificativa, String evidencia)
            throws Exception {
        var corpo = new java.util.HashMap<String, Object>();
        corpo.put("versao", a.get("versao").asLong());
        corpo.put("valor", valor);
        corpo.put("justificativa", justificativa);
        corpo.put("evidencia", evidencia);
        return json(200, enviar(PUT, rota(a, dc), JSON.writeValueAsString(corpo), analista));
    }

    private MockHttpServletResponse tentar(JsonNode a, String dc, String valor, Cookie acesso) throws Exception {
        return enviar(PUT, rota(a, dc),
                "{\"versao\":" + a.get("versao").asLong() + ",\"valor\":\"" + valor + "\"}", acesso);
    }

    private MockHttpServletResponse concluir(JsonNode a, Cookie acesso) throws Exception {
        return enviar(POST, "/api/avaliacoes/" + id(a) + "/concluir",
                "{\"versao\":" + a.get("versao").asLong() + ",\"restricaoConhecida\":\"NAO\"}", acesso);
    }

    private JsonNode ler(String rota) throws Exception {
        return json(200, ler(rota, analista));
    }

    private MockHttpServletResponse ler(String rota, Cookie acesso) throws Exception {
        return mvc.perform(get(rota).cookie(acesso)).andReturn().getResponse();
    }

    private List<String> nomes(String situacao) throws Exception {
        var nomes = new ArrayList<String>();
        ler("/api/sistemas?situacao=" + situacao).get("itens").forEach(s -> nomes.add(s.get("nome").asString()));
        return nomes;
    }

    private static void pendente(JsonNode a, String proximo) {
        var r = a.get("resultado");
        assertThat(r.get("status").asString()).isEqualTo("PENDENTE");
        assertThat(r.get("estrategia").isNull()).isTrue();
        assertThat(r.get("proximo").get("criterio").asString()).isEqualTo(proximo);
        assertThat(r.get("proximo").get("pergunta").asString()).isNotBlank();
    }

    private static List<String> caminho(JsonNode a) {
        var passos = new ArrayList<String>();
        a.get("resultado").get("caminho")
                .forEach(p -> passos.add(p.get("criterio").asString() + ":" + p.get("resposta").asString()));
        return passos;
    }

    private static List<String> ids(JsonNode pagina) {
        var ids = new ArrayList<String>();
        pagina.get("itens").forEach(i -> ids.add(id(i)));
        return ids;
    }

    private static String rota(JsonNode a, String dc) {
        return "/api/avaliacoes/" + id(a) + "/respostas/" + dc;
    }

    private static String id(JsonNode no) {
        return no.get("id").asString();
    }
}
