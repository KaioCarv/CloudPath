package br.unirio.cloudpath;

import static java.util.Map.entry;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import br.unirio.cloudpath.shared.seguranca.Perfil;
import br.unirio.cloudpath.suporte.ArvoreWer;
import br.unirio.cloudpath.suporte.Banco;
import br.unirio.cloudpath.suporte.TesteDeApi;
import java.sql.SQLException;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * Matriz de permissões do PDF (seção 5) aplicada a toda rota. Rota nova sem linha aqui faz o teste
 * falhar. Rotas com {id} recebem automaticamente o teste de acesso cruzado (T10).
 */
class AutorizacaoRotasTest extends TesteDeApi {

    private static final Set<Perfil> TODOS = EnumSet.allOf(Perfil.class);

    private static final Set<String> PUBLICAS = Set.of(
            "GET /api/auth/csrf", "POST /api/auth/login", "POST /api/auth/refresh", "POST /api/auth/logout",
            "POST /api/auth/senha/solicitar", "POST /api/auth/senha/redefinir");

    private static final Set<Perfil> ADMIN = EnumSet.of(Perfil.ADMINISTRADOR);
    private static final Set<Perfil> ANALISTA = EnumSet.of(Perfil.ANALISTA);
    private static final Set<Perfil> GESTOR = EnumSet.of(Perfil.GESTOR);
    private static final Set<Perfil> CONSULTA = EnumSet.of(Perfil.ADMINISTRADOR, Perfil.ANALISTA, Perfil.GESTOR);

    private static final Map<String, Set<Perfil>> PROTEGIDAS = Map.ofEntries(
            entry("GET /api/auth/me", TODOS),
            entry("POST /api/auth/senha/alterar", TODOS),
            entry("GET /api/usuarios", ADMIN),
            entry("GET /api/usuarios/{id}", ADMIN),
            entry("POST /api/usuarios", ADMIN),
            entry("PATCH /api/usuarios/{id}", ADMIN),
            entry("POST /api/usuarios/{id}/convite", ADMIN),
            entry("GET /api/sistemas", CONSULTA),
            entry("POST /api/sistemas", ANALISTA),
            entry("GET /api/sistemas/{id}", CONSULTA),
            entry("PATCH /api/sistemas/{id}", ANALISTA),
            entry("DELETE /api/sistemas/{id}", ANALISTA),
            entry("GET /api/sistemas/{id}/tecnologias", CONSULTA),
            entry("POST /api/sistemas/{id}/tecnologias", ANALISTA),
            entry("PATCH /api/sistemas/{id}/tecnologias/{tecnologiaId}", ANALISTA),
            entry("DELETE /api/sistemas/{id}/tecnologias/{tecnologiaId}", ANALISTA),
            entry("GET /api/sistemas/{id}/dependencias", CONSULTA),
            entry("POST /api/sistemas/{id}/dependencias", ANALISTA),
            entry("PATCH /api/sistemas/{id}/dependencias/{dependenciaId}", ANALISTA),
            entry("DELETE /api/sistemas/{id}/dependencias/{dependenciaId}", ANALISTA),
            entry("GET /api/avaliacoes", CONSULTA),
            entry("GET /api/avaliacoes/{id}", CONSULTA),
            entry("GET /api/avaliacoes/{id}/proximo", CONSULTA),
            entry("PUT /api/avaliacoes/{id}/respostas/{dc}", ANALISTA),
            entry("POST /api/avaliacoes/{id}/concluir", ANALISTA),
            entry("GET /api/avaliacoes/{id}/revisoes", CONSULTA),
            entry("POST /api/avaliacoes/{id}/revisoes", GESTOR),
            entry("GET /api/avaliacoes/{id}/relatorio", CONSULTA),
            entry("POST /api/avaliacoes/{id}/pre-requisitos/analise-restricao", GESTOR),
            entry("POST /api/avaliacoes/{id}/pre-requisitos/plano-desativacao", ANALISTA),
            entry("POST /api/avaliacoes/{id}/pre-requisitos/verificacao-dependencias", ANALISTA),
            entry("GET /api/sistemas/{id}/avaliacoes", CONSULTA),
            entry("POST /api/sistemas/{id}/avaliacoes", ANALISTA),
            entry("GET /api/modelos", CONSULTA),
            entry("GET /api/modelos/{id}", CONSULTA),
            entry("POST /api/modelos", ADMIN),
            entry("PATCH /api/modelos/{id}", ADMIN),
            entry("POST /api/modelos/{id}/validar", ADMIN),
            entry("POST /api/modelos/{id}/publicar", ADMIN));

    /** Corpo válido, para que a recusa só possa vir da permissão ou do escopo. */
    private static final Map<String, String> CORPOS = Map.ofEntries(
            entry("POST /api/auth/senha/alterar",
                    "{\"senhaAtual\":\"" + Banco.SENHA + "\",\"senha\":\"girafa azul no telhado\"}"),
            entry("POST /api/usuarios", "{\"nome\":\"Nova\",\"email\":\"%s@exemplo.test\",\"perfis\":[\"ANALISTA\"]}"),
            entry("PATCH /api/usuarios/{id}", "{\"versao\":0,\"nome\":\"Outro nome\"}"),
            entry("POST /api/sistemas",
                    "{\"nome\":\"Novo\",\"descricao\":\"D\",\"ambiente\":\"PRODUCAO\",\"criticidade\":\"ALTA\"}"),
            entry("PATCH /api/sistemas/{id}", "{\"versao\":0,\"nome\":\"Outro nome\"}"),
            entry("POST /api/sistemas/{id}/tecnologias", "{\"tipo\":\"Linguagem\",\"nome\":\"COBOL\"}"),
            entry("PATCH /api/sistemas/{id}/tecnologias/{tecnologiaId}", "{\"versao\":0,\"nome\":\"Outro nome\"}"),
            entry("POST /api/sistemas/{id}/dependencias",
                    "{\"nomeExterno\":\"X\",\"tipo\":\"API\",\"criticidade\":\"ALTA\",\"descricao\":\"D\"}"),
            entry("PATCH /api/sistemas/{id}/dependencias/{dependenciaId}", "{\"versao\":0,\"nomeExterno\":\"Y\"}"),
            entry("POST /api/sistemas/{id}/avaliacoes", "{\"modeloId\":\"" + ArvoreWer.ID + "\"}"),
            entry("PUT /api/avaliacoes/{id}/respostas/{dc}", "{\"versao\":0,\"valor\":\"NAO\"}"),
            entry("POST /api/avaliacoes/{id}/concluir", "{\"versao\":0,\"restricaoConhecida\":\"NAO\"}"),
            entry("POST /api/avaliacoes/{id}/revisoes", "{\"versao\":0,\"decisao\":\"CONFIRMA\"}"),
            entry("POST /api/avaliacoes/{id}/pre-requisitos/analise-restricao", "{\"descricao\":\"D\"}"),
            entry("POST /api/avaliacoes/{id}/pre-requisitos/plano-desativacao", "{\"descricao\":\"D\"}"),
            entry("POST /api/avaliacoes/{id}/pre-requisitos/verificacao-dependencias", "{\"descricao\":\"D\"}"),
            entry("POST /api/modelos",
                    "{\"identificador\":\"V-%s\",\"descricao\":\"D\",\"modeloBaseId\":\"" + ArvoreWer.ID + "\"}"),
            entry("PATCH /api/modelos/{id}", "{\"versao\":0,\"descricao\":\"Outra\"}"),
            entry("POST /api/modelos/{id}/publicar", "{\"versao\":0}"));

    /** Recursos de uma organização, para compor as rotas. */
    private record Alvos(
            UUID usuario, UUID sistema, UUID tecnologia, UUID dependencia, UUID modelo, UUID rascunho,
            UUID avaliacao, UUID concluida) {

        /** A avaliação é do autor indicado e tem o caminho completo, para que possa ser concluída. */
        static Alvos criar(UUID org, UUID autor) throws SQLException {
            UUID sistema = Banco.sistema(org, "Sistema");
            UUID modelo = Banco.modelo(org, true);
            UUID avaliacao = Banco.avaliacao(org, sistema, modelo, autor);
            Banco.comoApp(org, c -> Banco.responder(c, avaliacao, "DC1", "SIM"));
            return new Alvos(Banco.pessoaSemSenha(org, Perfil.ANALISTA).id(), sistema,
                    Banco.tecnologia(org, sistema), Banco.dependencia(org, sistema, null),
                    modelo, Banco.modelo(org, false), avaliacao,
                    Banco.avaliacaoConcluida(org, sistema, modelo, autor));
        }

        static Alvos inexistentes() {
            return new Alvos(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                    UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        }

        String compor(String metodo, String rota) {
            UUID id = switch (rota.split("/")[2]) {
                case "usuarios" -> usuario;
                // Consulta de analista e gestor só alcança o publicado; as demais rotas exigem rascunho.
                case "modelos" -> metodo.equals("GET") ? modelo : rascunho;
                // Revisão, pré-requisitos e relatório exigem avaliação concluída.
                case "avaliacoes" -> rota.matches(".*/(revisoes|relatorio|pre-requisitos/.*)") ? concluida : avaliacao;
                default -> sistema;
            };
            return rota.replace("{id}", String.valueOf(id)).replace("{dc}", "DC1")
                    .replace("{tecnologiaId}", tecnologia.toString())
                    .replace("{dependenciaId}", dependencia.toString());
        }
    }

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping mapeamento;

    private final Map<Perfil, Sessao> sessoes = new EnumMap<>(Perfil.class);
    private UUID org;
    private UUID analista;
    private Alvos proprios;
    private Alvos alheios;

    @BeforeEach
    void preparar() throws Exception {
        org = Banco.organizacao();
        for (Perfil p : TODOS) {
            var pessoa = Banco.pessoa(org, p);
            sessoes.put(p, entrar(pessoa));
            if (p == Perfil.ANALISTA) {
                analista = pessoa.id();
            }
        }
        proprios = Alvos.criar(org, analista);
        UUID outra = Banco.organizacao();
        alheios = Alvos.criar(outra, Banco.pessoaSemSenha(outra, Perfil.ANALISTA).id());
    }

    @Test
    void todaRotaTemPermissaoDeclarada() {
        var rotas = new TreeSet<String>();
        mapeamento.getHandlerMethods().forEach((info, metodo) -> info.getPatternValues().stream()
                .filter(p -> p.startsWith("/api/"))
                .forEach(p -> info.getMethodsCondition().getMethods().forEach(m -> rotas.add(m + " " + p))));
        var declaradas = new TreeSet<>(PUBLICAS);
        declaradas.addAll(PROTEGIDAS.keySet());
        assertThat(rotas).isEqualTo(declaradas);
    }

    @TestFactory
    Stream<DynamicTest> RF01_matrizDePermissoes() {
        return PROTEGIDAS.entrySet().stream().flatMap(rota -> Stream.of(
                        Stream.of(DynamicTest.dynamicTest(rota.getKey() + " sem sessão: 401",
                                () -> verificar(chamar(rota.getKey(), proprios, null), 401, "NAO_AUTENTICADO"))),
                        TODOS.stream().map(p -> rota.getValue().contains(p)
                                ? DynamicTest.dynamicTest(rota.getKey() + " " + p + ": permitido",

                                        // Alvos novos: o teste de uma rota de exclusão não pode afetar os demais.
                                        () -> assertThat(chamar(rota.getKey(), Alvos.criar(org, analista), p).getStatus())
                                                .isBetween(200, 204))
                                : DynamicTest.dynamicTest(rota.getKey() + " " + p + ": 403",
                                        () -> verificar(chamar(rota.getKey(), proprios, p), 403, "ACESSO_NEGADO"))))
                .flatMap(s -> s));
    }

    @TestFactory
    Stream<DynamicTest> T10_acessoCruzadoIgualAInexistente() {
        return PROTEGIDAS.entrySet().stream().filter(r -> r.getKey().contains("{id}")).map(rota ->
                DynamicTest.dynamicTest(rota.getKey(), () -> {
                    Perfil permitido = rota.getValue().iterator().next();
                    var alheio = chamar(rota.getKey(), alheios, permitido);
                    var inexistente = chamar(rota.getKey(), Alvos.inexistentes(), permitido);
                    verificar(alheio, 404, "NAO_ENCONTRADO");
                    assertThat(semIdentificadores(alheio)).isEqualTo(semIdentificadores(inexistente));
                }));
    }

    /** Item alheio sob um sistema próprio, e item próprio sob outro sistema da mesma organização. */
    @TestFactory
    Stream<DynamicTest> T10_itemAninhadoSoEAlcancadoPeloProprioSistema() {
        return PROTEGIDAS.keySet().stream().filter(r -> r.matches(".*\\{id}/.*Id}")).map(rota ->
                DynamicTest.dynamicTest(rota, () -> {
                    var itemAlheio = new Alvos(
                            null, proprios.sistema(), alheios.tecnologia(), alheios.dependencia(), null, null,
                            null, null);
                    var outroPai = new Alvos(
                            null, Banco.sistema(org, "Outro"), proprios.tecnologia(), proprios.dependencia(),
                            null, null, null, null);
                    verificar(chamar(rota, itemAlheio, Perfil.ANALISTA), 404, "NAO_ENCONTRADO");
                    verificar(chamar(rota, outroPai, Perfil.ANALISTA), 404, "NAO_ENCONTRADO");
                }));
    }

    private MockHttpServletResponse chamar(String rota, Alvos alvos, Perfil perfil) throws Exception {
        String[] partes = rota.split(" ");
        var req = comCsrf(request(HttpMethod.valueOf(partes[0]), alvos.compor(partes[0], partes[1])));
        if (partes[0].equals("DELETE")) {
            req.param("versao", "0");
        }
        if (CORPOS.containsKey(rota)) {
            req.contentType(MediaType.APPLICATION_JSON).content(CORPOS.get(rota).formatted(UUID.randomUUID()));
        }
        if (perfil != null) {
            req.cookie(sessoes.get(perfil).acesso());
        }
        var resposta = mvc.perform(req).andReturn().getResponse();
        if (perfil != null && sessao(resposta).acesso() != null) {
            // A troca de senha substitui a sessão, que é a mesma para as rotas seguintes.
            sessoes.put(perfil, sessao(resposta));
        }
        return resposta;
    }

    private static void verificar(MockHttpServletResponse resposta, int status, String codigo) throws Exception {
        assertThat(resposta.getStatus()).isEqualTo(status);
        assertThat(resposta.getContentType()).startsWith("application/problem+json");
        assertThat(resposta.getContentAsString()).contains("\"codigo\":\"" + codigo + "\"");
    }

    private static List<String> semIdentificadores(MockHttpServletResponse r) throws Exception {
        String corpo = r.getContentAsString().replaceAll("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}", "ID");
        return List.of(Integer.toString(r.getStatus()), corpo);
    }
}
