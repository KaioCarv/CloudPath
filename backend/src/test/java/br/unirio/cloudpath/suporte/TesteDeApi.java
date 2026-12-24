package br.unirio.cloudpath.suporte;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import jakarta.servlet.http.Cookie;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Aplicação completa, cadeia de segurança real e PostgreSQL real. */
@SpringBootTest
@AutoConfigureMockMvc
public abstract class TesteDeApi {

    protected static final JsonMapper JSON = JsonMapper.builder().build();

    static {
        Banco.iniciar();
        CaixaDeEmail.iniciar();
    }

    @Autowired
    protected MockMvc mvc;

    public record Sessao(Cookie acesso, Cookie renovacao) {}

    protected Cookie csrf() throws Exception {
        var cookie = mvc.perform(get("/api/auth/csrf")).andReturn().getResponse().getCookie("__Host-XSRF-TOKEN");
        assertThat(cookie).isNotNull();
        return cookie;
    }

    protected MockHttpServletRequestBuilder comCsrf(MockHttpServletRequestBuilder req) throws Exception {
        var token = csrf();
        return req.cookie(token).header("X-XSRF-TOKEN", token.getValue());
    }

    protected MockHttpServletResponse tentarLogin(String email, String senha, String origem) throws Exception {
        return mvc.perform(comCsrf(post("/api/auth/login"))
                        .with(r -> {
                            r.setRemoteAddr(origem);
                            return r;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"senha\":\"" + senha + "\"}"))
                .andReturn()
                .getResponse();
    }

    protected Sessao entrar(Banco.Pessoa pessoa) throws Exception {
        var resposta = tentarLogin(pessoa.email(), Banco.SENHA, origemUnica());
        assertThat(resposta.getStatus()).isEqualTo(204);
        return sessao(resposta);
    }

    protected MockHttpServletResponse enviar(HttpMethod metodo, String rota, String corpo, Cookie... cookies)
            throws Exception {
        var req = comCsrf(request(metodo, rota)).contentType(MediaType.APPLICATION_JSON).content(corpo);
        if (cookies.length > 0) {
            req.cookie(cookies);
        }
        return mvc.perform(req).andReturn().getResponse();
    }

    protected static String semCorrelacao(MockHttpServletResponse r) throws Exception {
        return r.getStatus() + r.getContentAsString().replaceAll("\"correlacaoId\":\"[^\"]+\"", "");
    }

    protected static Sessao sessao(MockHttpServletResponse resposta) {
        return new Sessao(resposta.getCookie("__Secure-cp_acesso"), resposta.getCookie("__Secure-cp_renovacao"));
    }

    protected static List<Integer> simultaneos(
            Callable<MockHttpServletResponse> uma, Callable<MockHttpServletResponse> outra) throws Exception {
        try (var executor = Executors.newFixedThreadPool(2)) {
            var codigos = new ArrayList<Integer>();
            for (var futuro : executor.invokeAll(List.of(uma, outra))) {
                codigos.add(futuro.get().getStatus());
            }
            return codigos;
        }
    }

    protected static JsonNode json(int esperado, MockHttpServletResponse r) throws Exception {
        assertThat(r.getStatus()).as(r.getContentAsString()).isEqualTo(esperado);
        return JSON.readTree(r.getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
    }

    protected static void recusado(int status, String codigo, MockHttpServletResponse r) throws Exception {
        assertThat(r.getStatus()).as(r.getContentAsString()).isEqualTo(status);
        assertThat(r.getContentAsString()).contains("\"codigo\":\"" + codigo + "\"");
    }

    protected static String origemUnica() {
        return "origem-" + UUID.randomUUID();
    }
}
