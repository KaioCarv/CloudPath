package br.unirio.cloudpath.suporte;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import jakarta.servlet.http.Cookie;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Aplicação completa, cadeia de segurança real e PostgreSQL real. */
@SpringBootTest
@AutoConfigureMockMvc
public abstract class TesteDeApi {

    static {
        Banco.iniciar();
        CaixaDeEmail.iniciar();
    }

    @Autowired
    protected MockMvc mvc;

    public record Sessao(Cookie acesso, Cookie renovacao) {}

    protected Cookie csrf() throws Exception {
        var cookie = mvc.perform(get("/api/auth/csrf")).andReturn().getResponse().getCookie("XSRF-TOKEN");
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
        return new Sessao(resposta.getCookie("cp_acesso"), resposta.getCookie("cp_renovacao"));
    }

    protected static String origemUnica() {
        return "origem-" + UUID.randomUUID();
    }
}
