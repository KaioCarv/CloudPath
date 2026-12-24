package br.unirio.cloudpath.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import br.unirio.cloudpath.shared.seguranca.Perfil;
import br.unirio.cloudpath.suporte.ArvoreWer;
import br.unirio.cloudpath.suporte.Banco;
import br.unirio.cloudpath.suporte.TesteDeApi;
import jakarta.servlet.http.Cookie;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.JsonNode;

/** RF11 a RF13, RN05 a RN07, RN11, T11, T19, D3 e D6. Permissões e acesso cruzado ficam em AutorizacaoRotasTest. */
class RevisaoTest extends TesteDeApi {

    private static final String RESTRICAO = "analise-restricao";
    private static final String PLANO = "plano-desativacao";
    private static final String VERIFICACAO = "verificacao-dependencias";

    private UUID org;
    private UUID modelo;
    private UUID sistema;
    private Banco.Pessoa autor;
    private Cookie analista;
    private Banco.Pessoa pessoaGestora;
    private Cookie gestor;

    @BeforeEach
    void preparar() throws Exception {
        org = Banco.organizacao();
        modelo = Banco.modelo(org, true);
        sistema = Banco.sistema(org, "Folha");
        // Acumula os dois perfis: só a autoria pode impedi-la de revisar.
        autor = Banco.pessoa(org, "Autoria sintética", Perfil.ANALISTA, Perfil.GESTOR);
        analista = entrar(autor).acesso();
        pessoaGestora = Banco.pessoa(org, "Gestão sintética", Perfil.GESTOR);
        gestor = entrar(pessoaGestora).acesso();
    }

    @Test
    void RF12_gestorConfirmaESituacaoPassaARevisada() throws Exception {
        String id = retain("NAO");
        var antes = aprovacao(id, gestor);
        assertThat(antes.get("situacao").asString()).isEqualTo("AGUARDANDO_REVISAO");
        assertThat(antes.get("versao").asInt()).isZero();
        assertThat(antes.get("podeRevisar").asBoolean()).isTrue();
        assertThat(antes.get("revisoes")).isEmpty();
        assertThat(exigidos(antes)).isEmpty();
        assertThat(aprovacao(id, analista).get("podeRevisar").asBoolean()).isFalse();

        var depois = json(201, revisar(id, 0, "CONFIRMA", null, " ", gestor));
        assertThat(depois.get("situacao").asString()).isEqualTo("CONFIRMADA");
        assertThat(depois.get("versao").asInt()).isEqualTo(1);
        var revisao = depois.get("revisoes").get(0);
        assertThat(revisao.get("numero").asInt()).isEqualTo(1);
        assertThat(revisao.get("motivo").isNull()).isTrue();
        assertThat(revisao.get("estrategiaAlternativa").isNull()).isTrue();
        assertThat(revisao.get("gestor").get("id").asString()).isEqualTo(pessoaGestora.id().toString());
        assertThat(revisao.get("gestor").get("nome").asString()).isEqualTo("Gestão sintética");
        assertThat(revisao.get("revisadaEm").isNull()).isFalse();
        assertThat(aprovacao(id, gestor)).isEqualTo(depois);
        assertThat(ler("/api/sistemas/" + sistema, gestor).get("situacao").asString()).isEqualTo("REVISADA");
        assertThat(ler("/api/sistemas?situacao=REVISADA", gestor).get("totalItens").asInt()).isEqualTo(1);
        assertThat(ler("/api/avaliacoes?situacao=REVISADA", gestor).get("totalItens").asInt()).isEqualTo(1);
        assertThat(Banco.acoesAuditadas(org)).contains("REVISAO_REGISTRADA");
    }

    @Test
    void T11_divergenciaPreservaARecomendacaoOriginal() throws Exception {
        String id = retain("NAO");
        var original = ler("/api/avaliacoes/" + id, gestor);
        var a = json(201, revisar(id, 0, "DIVERGE", "REHOST", " Prazo do contrato de hospedagem ", gestor));
        assertThat(a.get("situacao").asString()).isEqualTo("DIVERGENTE");
        assertThat(a.get("revisoes").get(0).get("estrategiaAlternativa").asString()).isEqualTo("REHOST");
        assertThat(a.get("revisoes").get(0).get("motivo").asString()).isEqualTo("Prazo do contrato de hospedagem");
        assertThat(ler("/api/avaliacoes/" + id, gestor)).isEqualTo(original);
        assertThat(original.get("recomendacao").get("estrategia").asString()).isEqualTo("RETAIN");
    }

    @Test
    void RN05_validaADecisao() throws Exception {
        String id = retain("NAO");
        campoInvalido("motivo", revisar(id, 0, "DIVERGE", "REHOST", null, gestor));
        campoInvalido("motivo", revisar(id, 0, "DIVERGE", "REHOST", "  ", gestor));
        campoInvalido("motivo", revisar(id, 0, "DIVERGE", "REHOST", "x".repeat(2001), gestor));
        campoInvalido("estrategiaAlternativa", revisar(id, 0, "DIVERGE", null, "M", gestor));
        campoInvalido("estrategiaAlternativa", revisar(id, 0, "DIVERGE", "RETAIN", "M", gestor));
        campoInvalido("estrategiaAlternativa", revisar(id, 0, "CONFIRMA", "REHOST", "M", gestor));
        recusado(400, "REQUISICAO_INVALIDA", revisar(id, 0, "DIVERGE", "REBUILD", "M", gestor));
        recusado(400, "DADOS_INVALIDOS", enviar(POST, rota(id, "revisoes"), "{\"versao\":0}", gestor));
        recusado(400, "DADOS_INVALIDOS", enviar(POST, rota(id, "revisoes"), "{\"decisao\":\"CONFIRMA\"}", gestor));
        assertThat(aprovacao(id, gestor).get("revisoes")).isEmpty();
    }

    @Test
    void T19_RN11_autorNaoRevisaNemAnalisaARestricaoDaPropriaAvaliacao() throws Exception {
        String id = retain("SIM");
        recusado(403, "AUTOR_NAO_REVISA", revisar(id, 0, "CONFIRMA", null, null, analista));
        recusado(403, "AUTOR_NAO_REVISA", registrar(id, RESTRICAO, "Parecer", analista));
        // A recusa por autoria vem antes da situação da avaliação.
        recusado(403, "AUTOR_NAO_REVISA", revisar(rascunho(modelo), 0, "CONFIRMA", null, null, analista));
        assertThat(Banco.acoesAuditadas(org)).doesNotContain("REVISAO_REGISTRADA", "PRE_REQUISITO_REGISTRADO");
    }

    /** RN06 com caminho que não passa por DC11: a restrição veio só da declaração. */
    @Test
    void RN06_restricaoDeclaradaBloqueiaAteAAnalise() throws Exception {
        String id = retain("SIM");
        var a = aprovacao(id, gestor);
        assertThat(a.get("situacao").asString()).isEqualTo("BLOQUEADA");
        assertThat(exigidos(a)).containsExactly("ANALISE_RESTRICAO");
        assertThat(ler("/api/sistemas/" + sistema, gestor).get("situacao").asString()).isEqualTo("AGUARDANDO_REVISAO");
        // Vale para qualquer estratégia, também ao divergir.
        pendente(revisar(id, 0, "CONFIRMA", null, null, gestor), "ANALISE_RESTRICAO");
        pendente(revisar(id, 0, "DIVERGE", "REHOST", "M", gestor), "ANALISE_RESTRICAO");

        var liberada = json(201, registrar(id, RESTRICAO, " Contrato permite a transferência ", gestor));
        assertThat(liberada.get("situacao").asString()).isEqualTo("AGUARDANDO_REVISAO");
        var registro = liberada.get("preRequisitos").get(0).get("registros").get(0);
        assertThat(registro.get("descricao").asString()).isEqualTo("Contrato permite a transferência");
        assertThat(registro.get("responsavel").get("nome").asString()).isEqualTo("Gestão sintética");
        assertThat(json(201, revisar(id, 0, "CONFIRMA", null, null, gestor)).get("situacao").asString())
                .isEqualTo("CONFIRMADA");
        assertThat(Banco.acoesAuditadas(org)).contains("PRE_REQUISITO_REGISTRADO");
    }

    @Test
    void RN06_dc11SimBloqueiaMesmoSemRestricaoDeclarada() throws Exception {
        String id = concluir(responder(ArvoreWer.ID, "DC5:NAO", "DC7:SIM", "DC9:SIM", "DC11:SIM"), "NAO");
        assertThat(exigidos(aprovacao(id, gestor))).containsExactly("ANALISE_RESTRICAO");
        pendente(revisar(id, 0, "CONFIRMA", null, null, gestor), "ANALISE_RESTRICAO");
    }

    /** RN06 trata de restrição conhecida: não verificada só gera aviso na interface. */
    @Test
    void D3_restricaoNaoVerificadaNaoBloqueia() throws Exception {
        String id = retain("NAO_VERIFICADA");
        assertThat(aprovacao(id, gestor).get("situacao").asString()).isEqualTo("AGUARDANDO_REVISAO");
        json(201, revisar(id, 0, "CONFIRMA", null, null, gestor));
    }

    @Test
    void RN07_retireRecomendadoExigePlanoEVerificacao() throws Exception {
        String id = concluir(responder(modelo, "DC1:NAO"), "NAO");
        var a = aprovacao(id, gestor);
        assertThat(a.get("situacao").asString()).isEqualTo("BLOQUEADA");
        assertThat(exigidos(a)).containsExactly("PLANO_DESATIVACAO", "VERIFICACAO_DEPENDENCIAS");
        pendente(revisar(id, 0, "CONFIRMA", null, null, gestor), "PLANO_DESATIVACAO", "VERIFICACAO_DEPENDENCIAS");
        json(201, registrar(id, PLANO, "Documento de plano 1", analista));
        pendente(revisar(id, 0, "CONFIRMA", null, null, gestor), "VERIFICACAO_DEPENDENCIAS");
        assertThat(json(201, registrar(id, VERIFICACAO, "Sem dependentes", analista)).get("situacao").asString())
                .isEqualTo("AGUARDANDO_REVISAO");
        assertThat(json(201, revisar(id, 0, "CONFIRMA", null, null, gestor)).get("situacao").asString())
                .isEqualTo("CONFIRMADA");
        // Aprovar não desativa nada.
        assertThat(ler("/api/sistemas/" + sistema, gestor).get("id").asString()).isEqualTo(sistema.toString());
    }

    @Test
    void RN07_retireComoAlternativaTambemExigeEManterNaoExige() throws Exception {
        String id = retain("NAO");
        pendente(revisar(id, 0, "DIVERGE", "RETIRE", "M", gestor), "PLANO_DESATIVACAO", "VERIFICACAO_DEPENDENCIAS");
        json(201, registrar(id, PLANO, "Plano", analista));
        json(201, registrar(id, VERIFICACAO, "Verificadas", analista));
        json(201, revisar(id, 0, "DIVERGE", "RETIRE", "M", gestor));

        // O inverso: Retire recomendado, sem plano, não impede divergir para manter o sistema.
        String retire = concluir(responder(modelo, "DC1:NAO"), "NAO");
        var a = json(201, revisar(retire, 0, "DIVERGE", "RETAIN", "M", gestor));
        assertThat(a.get("situacao").asString()).isEqualTo("DIVERGENTE");
        assertThat(exigidos(a)).isEmpty();
    }

    @Test
    void RF12_novaRevisaoPassaAValerEAAnteriorPermanece() throws Exception {
        String id = retain("NAO");
        json(201, revisar(id, 0, "CONFIRMA", null, "Primeira", gestor));
        recusado(409, "CONFLITO_DE_VERSAO", revisar(id, 0, "CONFIRMA", null, null, gestor));
        recusado(409, "CONFLITO_DE_VERSAO", revisar(id, 5, "CONFIRMA", null, null, gestor));
        var a = json(201, revisar(id, 1, "DIVERGE", "REHOST", "Segunda", gestor));
        assertThat(a.get("situacao").asString()).isEqualTo("DIVERGENTE");
        assertThat(textos(a.get("revisoes"), "motivo")).containsExactly("Segunda", "Primeira");
        assertThat(textos(a.get("revisoes"), "numero")).containsExactly("2", "1");
    }

    /** A outra revisão já foi gravada, mas não confirmada: a requisição não a vê e só o banco pode recusá-la. */
    @Test
    void RNF15_revisoesSimultaneasNaoSeSobrepoem() throws Exception {
        String id = retain("NAO");
        try (var executor = Executors.newSingleThreadExecutor()) {
            var requisicao = Banco.comoApp(org, c -> {
                Banco.revisar(c, UUID.fromString(id), 1, pessoaGestora.id());
                var futuro = executor.submit(() -> revisar(id, 0, "DIVERGE", "REHOST", "M", gestor));
                Banco.esperarBloqueio(c);
                return futuro;
            });
            recusado(409, "CONFLITO_DE_VERSAO", requisicao.get());
        }
        assertThat(aprovacao(id, gestor).get("revisoes")).hasSize(1);
    }

    @Test
    void D3_corrigirPreRequisitoMantemORegistroAnterior() throws Exception {
        String id = retain("NAO");
        json(201, registrar(id, PLANO, "Versão 1", analista));
        var colega = entrar(Banco.pessoa(org, Perfil.ANALISTA)).acesso();
        var a = json(201, registrar(id, PLANO, "Versão 2", colega));
        var plano = a.get("preRequisitos").get(1);
        assertThat(plano.get("tipo").asString()).isEqualTo("PLANO_DESATIVACAO");
        assertThat(plano.get("exigido").asBoolean()).isFalse();
        assertThat(textos(plano.get("registros"), "descricao")).containsExactly("Versão 2", "Versão 1");
        for (String corpo : List.of("{}", "{\"descricao\":\" \"}", "{\"descricao\":\"" + "x".repeat(4001) + "\"}",
                "{\"descricao\":\"D\",\"evidencia\":\"" + "x".repeat(1001) + "\"}")) {
            recusado(400, "DADOS_INVALIDOS", enviar(POST, rota(id, "pre-requisitos/" + PLANO), corpo, analista));
        }
    }

    @Test
    void RF12_rascunhoNaoTemRevisaoNemRelatorio() throws Exception {
        String id = rascunho(modelo);
        recusado(409, "AVALIACAO_NAO_CONCLUIDA", revisar(id, 0, "CONFIRMA", null, null, gestor));
        recusado(409, "AVALIACAO_NAO_CONCLUIDA", registrar(id, RESTRICAO, "D", gestor));
        recusado(409, "AVALIACAO_NAO_CONCLUIDA", registrar(id, PLANO, "D", analista));
        for (String recurso : List.of("revisoes", "relatorio")) {
            recusado(409, "AVALIACAO_NAO_CONCLUIDA", obter(rota(id, recurso), gestor));
        }
    }

    @Test
    void L37_sistemaExcluidoSoPermiteConsulta() throws Exception {
        String id = retain("NAO");
        assertThat(enviar(DELETE, "/api/sistemas/" + sistema + "?versao=0", "", analista).getStatus()).isEqualTo(204);
        recusado(409, "SISTEMA_EXCLUIDO", revisar(id, 0, "CONFIRMA", null, null, gestor));
        recusado(409, "SISTEMA_EXCLUIDO", registrar(id, PLANO, "D", analista));
        assertThat(aprovacao(id, gestor).get("podeRevisar").asBoolean()).isFalse();
        assertThat(ler(rota(id, "relatorio"), gestor).get("avaliacao").get("sistema").get("excluido").asBoolean())
                .isTrue();
        // RF11: o histórico do sistema excluído continua acessível, para comparação.
        assertThat(ler("/api/avaliacoes?status=CONCLUIDA&sistemaId=" + sistema, gestor).get("totalItens").asInt())
                .isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMINISTRADOR", "ANALISTA", "GESTOR"})
    void RF13_relatorioTemAtivoVersaoRespostasCaminhoERevisao(String perfil) throws Exception {
        Banco.tecnologia(org, sistema);
        Banco.dependencia(org, sistema, null);
        String id = concluir(responder(ArvoreWer.ID, "DC5:SIM", "DC2:NAO", "DC12:NAO"), "SIM");
        json(201, registrar(id, RESTRICAO, "Parecer", gestor));
        json(201, revisar(id, 0, "DIVERGE", "REHOST", "Motivo", gestor));
        var leitor = entrar(Banco.pessoa(org, Perfil.valueOf(perfil))).acesso();
        var resposta = obter(rota(id, "relatorio"), leitor);
        var r = json(200, resposta);
        assertThat(r.get("emitidoEm").isNull()).isFalse();
        var a = r.get("avaliacao");
        assertThat(a.get("ativo").get("nome").asString()).isEqualTo("Folha");
        assertThat(a.get("ativo").get("tecnologias")).hasSize(1);
        assertThat(a.get("ativo").get("dependencias")).hasSize(1);
        assertThat(a.get("modelo").get("identificador").asString()).isEqualTo("WER-2025-v1");
        assertThat(textos(a.get("resultado").get("caminho"), "criterio")).containsExactly("DC5", "DC2", "DC12");
        assertThat(textos(a.get("resultado").get("caminho"), "resposta")).containsExactly("SIM", "NAO", "NAO");
        assertThat(a.get("recomendacao").get("estrategia").asString()).isEqualTo("REPLATFORM");
        assertThat(a.get("restricao").get("descricao").asString()).isEqualTo("Contrato sintético");
        assertThat(r.get("aprovacao").get("situacao").asString()).isEqualTo("DIVERGENTE");
        assertThat(r.get("aprovacao").get("revisoes").get(0).get("motivo").asString()).isEqualTo("Motivo");
        // RNF03: nomes de quem decidiu, sem e-mail.
        assertThat(resposta.getContentAsString()).doesNotContain("@");
    }

    private String retain(String restricao) throws Exception {
        return concluir(responder(modelo, "DC1:SIM"), restricao);
    }

    private String rascunho(UUID modeloId) throws Exception {
        return responder(modeloId).get("id").asString();
    }

    /** Cria a avaliação e responde na ordem dada. */
    private JsonNode responder(UUID modeloId, String... respostas) throws Exception {
        var a = json(201, enviar(POST, "/api/sistemas/" + sistema + "/avaliacoes",
                "{\"modeloId\":\"" + modeloId + "\"}", analista));
        for (String r : respostas) {
            String[] partes = r.split(":");
            a = json(200, enviar(PUT, rota(a.get("id").asString(), "respostas/" + partes[0]),
                    "{\"versao\":" + a.get("versao").asLong() + ",\"valor\":\"" + partes[1] + "\"}", analista));
        }
        return a;
    }

    private String concluir(JsonNode a, String restricao) throws Exception {
        var corpo = new HashMap<String, Object>();
        corpo.put("versao", a.get("versao").asLong());
        corpo.put("restricaoConhecida", restricao);
        corpo.put("restricaoDescricao", restricao.equals("SIM") ? "Contrato sintético" : null);
        String id = a.get("id").asString();
        json(200, enviar(POST, rota(id, "concluir"), JSON.writeValueAsString(corpo), analista));
        return id;
    }

    private MockHttpServletResponse revisar(
            String id, int versao, String decisao, String alternativa, String motivo, Cookie acesso) throws Exception {
        var corpo = new HashMap<String, Object>();
        corpo.put("versao", versao);
        corpo.put("decisao", decisao);
        corpo.put("estrategiaAlternativa", alternativa);
        corpo.put("motivo", motivo);
        return enviar(POST, rota(id, "revisoes"), JSON.writeValueAsString(corpo), acesso);
    }

    private MockHttpServletResponse registrar(String id, String tipo, String descricao, Cookie acesso)
            throws Exception {
        return enviar(POST, rota(id, "pre-requisitos/" + tipo), "{\"descricao\":\"" + descricao + "\"}", acesso);
    }

    private JsonNode aprovacao(String id, Cookie acesso) throws Exception {
        return ler(rota(id, "revisoes"), acesso);
    }

    private JsonNode ler(String rota, Cookie acesso) throws Exception {
        return json(200, obter(rota, acesso));
    }

    private MockHttpServletResponse obter(String rota, Cookie acesso) throws Exception {
        return mvc.perform(get(rota).cookie(acesso)).andReturn().getResponse();
    }

    private static void pendente(MockHttpServletResponse r, String... tipos) throws Exception {
        var corpo = json(409, r);
        assertThat(corpo.get("codigo").asString()).isEqualTo("PRE_REQUISITO_PENDENTE");
        var pendencias = new ArrayList<String>();
        corpo.get("pendencias").forEach(p -> pendencias.add(p.asString()));
        assertThat(pendencias).containsExactly(tipos);
    }

    private static void campoInvalido(String campo, MockHttpServletResponse r) throws Exception {
        var corpo = json(400, r);
        assertThat(corpo.get("codigo").asString()).isEqualTo("DADOS_INVALIDOS");
        assertThat(textos(corpo.get("camposInvalidos"), "campo")).containsExactly(campo);
    }

    private static List<String> exigidos(JsonNode aprovacao) {
        var tipos = new ArrayList<String>();
        aprovacao.get("preRequisitos").forEach(p -> {
            if (p.get("exigido").asBoolean()) {
                tipos.add(p.get("tipo").asString());
            }
        });
        return tipos;
    }

    private static List<String> textos(JsonNode lista, String campo) {
        var textos = new ArrayList<String>();
        lista.forEach(i -> textos.add(i.get(campo).asString()));
        return textos;
    }

    private static String rota(String id, String recurso) {
        return "/api/avaliacoes/" + id + "/" + recurso;
    }
}
