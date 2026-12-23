package br.unirio.cloudpath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import br.unirio.cloudpath.shared.seguranca.Perfil;
import br.unirio.cloudpath.suporte.Banco;
import br.unirio.cloudpath.suporte.TesteDeApi;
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

    private static final Map<String, Set<Perfil>> PROTEGIDAS = Map.of(
            "GET /api/auth/me", TODOS,
            "GET /api/usuarios", EnumSet.of(Perfil.ADMINISTRADOR),
            "GET /api/usuarios/{id}", EnumSet.of(Perfil.ADMINISTRADOR),
            "POST /api/usuarios", EnumSet.of(Perfil.ADMINISTRADOR),
            "PATCH /api/usuarios/{id}", EnumSet.of(Perfil.ADMINISTRADOR),
            "POST /api/usuarios/{id}/convite", EnumSet.of(Perfil.ADMINISTRADOR));

    /** Corpo válido, para que a recusa só possa vir da permissão ou do escopo. */
    private static final Map<String, String> CORPOS = Map.of(
            "POST /api/usuarios", "{\"nome\":\"Nova\",\"email\":\"%s@exemplo.test\",\"perfis\":[\"ANALISTA\"]}",
            "PATCH /api/usuarios/{id}", "{\"versao\":0,\"nome\":\"Outro nome\"}");

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping mapeamento;

    private final Map<Perfil, Sessao> sessoes = new EnumMap<>(Perfil.class);
    private UUID idProprio;
    private UUID idAlheio;

    @BeforeEach
    void preparar() throws Exception {
        UUID org = Banco.organizacao();
        for (Perfil p : TODOS) {
            var pessoa = Banco.pessoa(org, p);
            sessoes.put(p, entrar(pessoa));
        }
        idProprio = Banco.pessoaSemSenha(org, Perfil.ANALISTA).id();
        idAlheio = Banco.pessoaSemSenha(Banco.organizacao(), Perfil.ANALISTA).id();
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
                                () -> verificar(chamar(rota.getKey(), idProprio, null), 401, "NAO_AUTENTICADO"))),
                        TODOS.stream().map(p -> rota.getValue().contains(p)
                                ? DynamicTest.dynamicTest(rota.getKey() + " " + p + ": permitido",
                                        () -> assertThat(chamar(rota.getKey(), idProprio, p).getStatus()).isBetween(200, 204))
                                : DynamicTest.dynamicTest(rota.getKey() + " " + p + ": 403",
                                        () -> verificar(chamar(rota.getKey(), idProprio, p), 403, "ACESSO_NEGADO"))))
                .flatMap(s -> s));
    }

    @TestFactory
    Stream<DynamicTest> T10_acessoCruzadoIgualAInexistente() {
        return PROTEGIDAS.entrySet().stream().filter(r -> r.getKey().contains("{id}")).map(rota ->
                DynamicTest.dynamicTest(rota.getKey(), () -> {
                    Perfil permitido = rota.getValue().iterator().next();
                    var alheio = chamar(rota.getKey(), idAlheio, permitido);
                    var inexistente = chamar(rota.getKey(), UUID.randomUUID(), permitido);
                    verificar(alheio, 404, "NAO_ENCONTRADO");
                    assertThat(semIdentificadores(alheio)).isEqualTo(semIdentificadores(inexistente));
                }));
    }

    private MockHttpServletResponse chamar(String rota, UUID id, Perfil perfil) throws Exception {
        String[] partes = rota.split(" ");
        var req = comCsrf(request(HttpMethod.valueOf(partes[0]), partes[1].replace("{id}", id.toString())));
        if (CORPOS.containsKey(rota)) {
            req.contentType(MediaType.APPLICATION_JSON).content(CORPOS.get(rota).formatted(UUID.randomUUID()));
        }
        if (perfil != null) {
            req.cookie(sessoes.get(perfil).acesso());
        }
        return mvc.perform(req).andReturn().getResponse();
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
