package br.unirio.cloudpath.identity;

import static br.unirio.cloudpath.suporte.Banco.atualizar;
import static br.unirio.cloudpath.suporte.Banco.comoApp;
import static br.unirio.cloudpath.suporte.Banco.comoDono;
import static br.unirio.cloudpath.suporte.Banco.textos;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.unirio.cloudpath.shared.seguranca.Perfil;
import br.unirio.cloudpath.suporte.Banco;
import br.unirio.cloudpath.suporte.Banco.Pessoa;
import br.unirio.cloudpath.suporte.TesteDeApi;
import jakarta.servlet.http.Cookie;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletResponse;

/** RF01 e RNF01. */
class AutenticacaoTest extends TesteDeApi {

    private Pessoa pessoa;

    @BeforeEach
    void preparar() throws Exception {
        pessoa = Banco.pessoa(Banco.organizacao(), Perfil.ANALISTA, Perfil.GESTOR);
    }

    @Test
    void loginGravaCookiesProtegidosESessaoIdentificaUsuario() throws Exception {
        var resposta = tentarLogin(pessoa.email().toUpperCase(), Banco.SENHA, origemUnica());
        assertThat(resposta.getStatus()).isEqualTo(204);
        assertThat(resposta.getHeaders("Set-Cookie"))
                .filteredOn(c -> c.startsWith("__Secure-cp_"))
                .hasSize(2)
                .allSatisfy(c -> assertThat(c).contains("HttpOnly", "Secure", "SameSite=Strict"))
                .anySatisfy(c -> assertThat(c).startsWith("__Secure-cp_acesso=").contains("Path=/api;", "Max-Age=600"))
                .anySatisfy(c -> assertThat(c).startsWith("__Secure-cp_renovacao=").contains("Path=/api/auth;"));

        mvc.perform(get("/api/auth/me").cookie(sessao(resposta).acesso()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(pessoa.id().toString()))
                .andExpect(jsonPath("$.perfis[0]").value("ANALISTA"))
                .andExpect(jsonPath("$.perfis[1]").value("GESTOR"))
                .andExpect(jsonPath("$.organizacao.id").value(pessoa.organizacaoId().toString()))
                .andExpect(jsonPath("$.senhaHash").doesNotExist());
        assertThat(Banco.acoesAuditadas(pessoa.organizacaoId())).containsExactly("LOGIN_REALIZADO");
    }

    @Test
    void bancoNaoGuardaOToken() throws Exception {
        var s = entrar(pessoa);
        var linhas = comoApp(pessoa.organizacaoId(), c -> textos(c, "select sessao::text from sessao"));
        assertThat(linhas).hasSize(2).noneMatch(
                l -> l.contains(s.acesso().getValue()) || l.contains(s.renovacao().getValue()));
    }

    @Test
    void recusasSaoIndistinguiveis() throws Exception {
        var inativo = Banco.pessoa(pessoa.organizacaoId(), Perfil.ANALISTA);
        definir(inativo, "update usuario set ativo = false where id = ?", inativo.id());
        var semSenha = Banco.pessoa(pessoa.organizacaoId(), Perfil.ANALISTA);
        definir(semSenha, "update usuario set senha_hash = null where id = ?", semSenha.id());
        var orgInativa = Banco.pessoa(Banco.organizacao(), Perfil.ANALISTA);
        definir(orgInativa, "update organizacao set status = 'INATIVA'");

        var respostas = List.of(
                tentarLogin(pessoa.email(), "senha-errada", origemUnica()),
                tentarLogin("ninguem@exemplo.test", Banco.SENHA, origemUnica()),
                tentarLogin(inativo.email(), Banco.SENHA, origemUnica()),
                tentarLogin(semSenha.email(), Banco.SENHA, origemUnica()),
                tentarLogin(orgInativa.email(), Banco.SENHA, origemUnica()));
        for (var r : respostas) {
            assertThat(r.getStatus()).isEqualTo(401);
            assertThat(r.getContentAsString()).contains("CREDENCIAIS_INVALIDAS");
            assertThat(r.getCookie("__Secure-cp_acesso")).isNull();
            assertThat(semCorrelacao(r)).isEqualTo(semCorrelacao(respostas.getFirst()));
        }
    }

    @Test
    void T14_excessoDeTentativasBloqueiaERegistraAuditoria() throws Exception {
        String origem = origemUnica();
        for (int i = 0; i < 5; i++) {
            assertThat(tentarLogin(pessoa.email(), "senha-errada", origem).getStatus()).isEqualTo(401);
        }
        var bloqueada = tentarLogin(pessoa.email(), Banco.SENHA, origem);
        assertThat(bloqueada.getStatus()).isEqualTo(429);
        assertThat(bloqueada.getContentAsString()).contains("MUITAS_TENTATIVAS");
        assertThat(Integer.parseInt(bloqueada.getHeader("Retry-After"))).isBetween(1, 900);
        assertThat(Banco.acoesAuditadas(pessoa.organizacaoId()))
                .filteredOn("LOGIN_BLOQUEADO"::equals).hasSize(1);
        assertThat(tentarLogin(pessoa.email(), Banco.SENHA, origemUnica()).getStatus()).isEqualTo(204);
    }

    @Test
    void T14_tentativasSimultaneasNaoBurlamOLimite() throws Exception {
        String origem = origemUnica();
        Callable<Integer> tentativa = () -> tentarLogin(pessoa.email(), "senha-errada", origem).getStatus();
        try (var executor = Executors.newFixedThreadPool(6)) {
            var status = executor.invokeAll(Collections.nCopies(12, tentativa)).stream().map(f -> {
                try {
                    return f.get();
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }).toList();
            assertThat(status).filteredOn(s -> s == 401).hasSize(5);
            assertThat(status).filteredOn(s -> s == 429).hasSize(7);
        }
    }

    @Test
    void renovacaoRotacionaOsTokens() throws Exception {
        var antiga = entrar(pessoa);
        var resposta = renovar(antiga.renovacao());
        assertThat(resposta.getStatus()).isEqualTo(204);
        var nova = sessao(resposta);
        assertThat(nova.renovacao().getValue()).isNotEqualTo(antiga.renovacao().getValue());
        assertThat(statusAtual(nova.acesso())).isEqualTo(200);
    }

    @Test
    void respostaPerdidaNaoEncerraASessao() throws Exception {
        var antiga = entrar(pessoa);
        renovar(antiga.renovacao());
        var repetida = renovar(antiga.renovacao());
        assertThat(repetida.getStatus()).isEqualTo(204);
        assertThat(statusAtual(sessao(repetida).acesso())).isEqualTo(200);
        assertThat(Banco.acoesAuditadas(pessoa.organizacaoId())).containsExactly("LOGIN_REALIZADO");
    }

    @Test
    void reusoForaDaToleranciaRevogaAFamilia() throws Exception {
        var antiga = entrar(pessoa);
        var nova = sessao(renovar(antiga.renovacao()));
        definir(pessoa, "update sessao set usada_em = usada_em - interval '11 seconds' where usada_em is not null");
        assertThat(renovar(antiga.renovacao()).getStatus()).isEqualTo(401);
        assertThat(statusAtual(nova.acesso())).isEqualTo(401);
        assertThat(renovar(nova.renovacao()).getStatus()).isEqualTo(401);
        assertThat(Banco.acoesAuditadas(pessoa.organizacaoId())).contains("REUSO_DE_RENOVACAO_DETECTADO");
    }

    @Test
    void renovacoesSimultaneasMantemASessao() throws Exception {
        var s = entrar(pessoa);
        Callable<Integer> renovacao = () -> renovar(s.renovacao()).getStatus();
        try (var executor = Executors.newFixedThreadPool(2)) {
            var futuros = executor.invokeAll(List.of(renovacao, renovacao));
            assertThat(List.of(futuros.get(0).get(), futuros.get(1).get())).containsExactly(204, 204);
        }
        assertThat(Banco.consultarComoApp(pessoa.organizacaoId(),
                "select count(*) from sessao where revogada_em is not null")).containsExactly("0");
        definir(pessoa, "update sessao set usada_em = usada_em - interval '11 seconds' where usada_em is not null");
        assertThat(renovar(s.renovacao()).getStatus()).isEqualTo(401);
        assertThat(statusAtual(s.acesso())).isEqualTo(401);
    }

    /** A resposta pode chegar depois da de um login feito em paralelo e apagaria a sessão nova. */
    @Test
    void renovacaoRecusadaNaoAlteraCookies() throws Exception {
        var semCookie = mvc.perform(comCsrf(post("/api/auth/refresh"))).andReturn().getResponse();
        var comTokenInvalido = renovar(new Cookie("__Secure-cp_renovacao", "inventado"));
        for (var r : List.of(semCookie, comTokenInvalido)) {
            assertThat(r.getStatus()).isEqualTo(401);
            assertThat(r.getHeaders("Set-Cookie")).noneMatch(c -> c.startsWith("__Secure-cp_"));
        }
    }

    @Test
    void tiposDeTokenNaoSaoIntercambiaveis() throws Exception {
        var s = entrar(pessoa);
        assertThat(statusAtual(new Cookie("__Secure-cp_acesso", s.renovacao().getValue()))).isEqualTo(401);
        assertThat(renovar(new Cookie("__Secure-cp_renovacao", s.acesso().getValue())).getStatus()).isEqualTo(401);
        assertThat(renovar(new Cookie("__Secure-cp_renovacao", "inventado")).getStatus()).isEqualTo(401);
    }

    @Test
    void acessoExpiradoERecusadoMasPodeSerRenovado() throws Exception {
        var s = entrar(pessoa);
        definir(pessoa, """
                update sessao set criada_em = now() - interval '1 hour', expira_em = now() - interval '1 second'
                 where tipo = 'ACESSO'
                """);
        assertThat(statusAtual(s.acesso())).isEqualTo(401);
        assertThat(renovar(s.renovacao()).getStatus()).isEqualTo(204);
    }

    @Test
    void logoutInvalidaOAcessoDeImediato() throws Exception {
        var s = entrar(pessoa);
        var resposta = mvc.perform(comCsrf(post("/api/auth/logout")).cookie(s.acesso(), s.renovacao()))
                .andReturn().getResponse();
        assertThat(resposta.getStatus()).isEqualTo(204);
        assertThat(resposta.getCookie("__Secure-cp_acesso").getMaxAge()).isZero();
        assertThat(statusAtual(s.acesso())).isEqualTo(401);
        assertThat(renovar(s.renovacao()).getStatus()).isEqualTo(401);
        mvc.perform(comCsrf(post("/api/auth/logout")).cookie(s.renovacao())).andExpect(status().isNoContent());
        assertThat(Banco.acoesAuditadas(pessoa.organizacaoId()))
                .containsExactly("LOGIN_REALIZADO", "LOGOUT_REALIZADO");
    }

    @Test
    void RNF01_novoLoginNoMesmoNavegadorEncerraASessaoAnterior() throws Exception {
        var s = entrar(pessoa);
        String credenciais = "{\"email\":\"" + pessoa.email() + "\",\"senha\":\"%s\"}";
        assertThat(enviar(HttpMethod.POST, "/api/auth/login", credenciais.formatted("incorreta"), s.acesso(), s.renovacao())
                .getStatus()).isEqualTo(401);
        assertThat(statusAtual(s.acesso())).as("login recusado não encerra a sessão").isEqualTo(200);

        var nova = sessao(enviar(HttpMethod.POST, "/api/auth/login", credenciais.formatted(Banco.SENHA),
                s.acesso(), s.renovacao()));
        assertThat(statusAtual(nova.acesso())).isEqualTo(200);
        assertThat(statusAtual(s.acesso())).isEqualTo(401);
        assertThat(renovar(s.renovacao()).getStatus()).isEqualTo(401);
    }

    @Test
    void desativacaoValeParaSessaoAberta() throws Exception {
        var s = entrar(pessoa);
        definir(pessoa, "update usuario set ativo = false where id = ?", pessoa.id());
        assertThat(statusAtual(s.acesso())).isEqualTo(401);
        assertThat(renovar(s.renovacao()).getStatus()).isEqualTo(401);
    }

    @Test
    void loginComSenhaTrocadaDuranteAConferenciaERecusado() throws Exception {
        try (var executor = Executors.newSingleThreadExecutor()) {
            var login = comoApp(pessoa.organizacaoId(), c -> {
                atualizar(c, "update usuario set senha_hash = 'outra' where id = ?", pessoa.id());
                var futuro = executor.submit(() -> tentarLogin(pessoa.email(), Banco.SENHA, origemUnica()));
                // O login já conferiu a senha antiga e aguarda a linha do usuário.
                Banco.esperarBloqueio(c);
                return futuro;
            });
            assertThat(login.get().getStatus()).isEqualTo(401);
        }
        assertThat(Banco.consultarComoApp(pessoa.organizacaoId(), "select count(*) from sessao")).containsExactly("0");
    }

    @Test
    void escritaSemCsrfERejeitada() throws Exception {
        var s = entrar(pessoa);
        for (String rota : List.of("login", "refresh", "logout")) {
            mvc.perform(post("/api/auth/" + rota).cookie(s.acesso(), s.renovacao()))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.codigo").value("CSRF_INVALIDO"));
        }
        mvc.perform(post("/api/auth/logout").cookie(csrf(), s.renovacao()).header("X-XSRF-TOKEN", "errado"))
                .andExpect(status().isForbidden());
        assertThat(statusAtual(s.acesso())).isEqualTo(200);
    }

    private int statusAtual(Cookie acesso) throws Exception {
        return mvc.perform(get("/api/auth/me").cookie(acesso)).andReturn().getResponse().getStatus();
    }

    private MockHttpServletResponse renovar(Cookie renovacao) throws Exception {
        return mvc.perform(comCsrf(post("/api/auth/refresh")).cookie(renovacao)).andReturn().getResponse();
    }

    private static void definir(Pessoa p, String sql, Object... parametros) throws Exception {
        comoDono(p.organizacaoId(), c -> atualizar(c, sql, parametros));
    }
}
