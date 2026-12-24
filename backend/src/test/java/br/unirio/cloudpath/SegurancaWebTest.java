package br.unirio.cloudpath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.unirio.cloudpath.shared.seguranca.Perfil;
import br.unirio.cloudpath.suporte.Banco;
import br.unirio.cloudpath.suporte.TesteDeApi;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/** RNF13: cabeçalhos, CORS e formato de erro. */
class SegurancaWebTest extends TesteDeApi {

    @Test
    void respostasTemCabecalhosDeSeguranca() throws Exception {
        mvc.perform(get("/api/auth/me").secure(true))
                .andExpect(header().string("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(header().string("Cross-Origin-Resource-Policy", "same-origin"))
                .andExpect(header().exists("Strict-Transport-Security"))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(header().exists("X-Correlacao-Id"));
    }

    @Test
    void outraOrigemNaoRecebePermissaoCors() throws Exception {
        mvc.perform(get("/api/auth/csrf").header("Origin", "https://malicioso.test"))
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    @Test
    void validacaoInformaCamposEmPortugues() throws Exception {
        mvc.perform(comCsrf(post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Accept-Language", "en")
                        .content("{\"email\":\"invalido\",\"senha\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.camposInvalidos.length()").value(2))
                .andExpect(jsonPath("$.camposInvalidos[?(@.campo=='senha')].mensagem").value("não deve estar em branco"));
    }

    @Test
    void errosNaoExpoemDetalhesInternos() throws Exception {
        var malformado = mvc.perform(comCsrf(post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":"))
                .andExpect(status().isBadRequest()).andReturn().getResponse().getContentAsString();
        assertThat(malformado).contains("REQUISICAO_INVALIDA").doesNotContain("jackson", "Exception", "trace");

        var acesso = entrar(Banco.pessoa(Banco.organizacao(), Perfil.ANALISTA)).acesso();
        mvc.perform(get("/api/nao-existe").cookie(acesso))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NAO_ENCONTRADO"));
        mvc.perform(get("/api/nao-existe")).andExpect(status().isUnauthorized());
    }

    @Test
    void apenasSaudeEPublicaEContratoFicaDesligadoPorPadrao() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());
        mvc.perform(get("/actuator/env")).andExpect(status().isUnauthorized());
        mvc.perform(get("/v3/api-docs")).andExpect(status().isNotFound());
    }
}
