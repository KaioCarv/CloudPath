package br.unirio.cloudpath.identity;

import static br.unirio.cloudpath.suporte.Banco.atualizar;
import static br.unirio.cloudpath.suporte.Banco.comoDono;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.unirio.cloudpath.shared.seguranca.Perfil;
import br.unirio.cloudpath.suporte.Banco;
import br.unirio.cloudpath.suporte.Banco.Pessoa;
import br.unirio.cloudpath.suporte.CaixaDeEmail;
import br.unirio.cloudpath.suporte.TesteDeApi;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/** RF23 e RNF01: senha por link de uso único (ADR 0009). */
class SenhaTest extends TesteDeApi {

    static final String REDEFINICAO = "Redefinição de senha";
    private static final String NOVA = "girafa azul no telhado";

    @Autowired
    @Qualifier("applicationTaskExecutor")
    ThreadPoolTaskExecutor segundoPlano;

    private Pessoa pessoa;

    @BeforeEach
    void preparar() throws Exception {
        pessoa = Banco.pessoa(Banco.organizacao(), Perfil.ANALISTA);
    }

    @Test
    void RF23_redefinicaoTrocaASenhaEncerraSessoesEAvisa() throws Exception {
        var antiga = entrar(pessoa);
        String token = pedirLink(pessoa);

        assertThat(redefinir(token, NOVA).getStatus()).isEqualTo(204);

        mvc.perform(get("/api/auth/me").cookie(antiga.acesso())).andExpect(status().isUnauthorized());
        mvc.perform(comCsrf(post("/api/auth/refresh")).cookie(antiga.renovacao())).andExpect(status().isUnauthorized());
        assertThat(tentarLogin(pessoa.email(), Banco.SENHA, origemUnica()).getStatus()).isEqualTo(401);
        assertThat(tentarLogin(pessoa.email(), NOVA, origemUnica()).getStatus()).isEqualTo(204);
        assertThat(CaixaDeEmail.aguardar(pessoa.email(), "senha do CloudPath foi definida")).doesNotContain(token);
        assertThat(Banco.acoesAuditadas(pessoa.organizacaoId())).containsSubsequence(
                "LOGIN_REALIZADO", "REDEFINICAO_DE_SENHA_SOLICITADA", "SENHA_DEFINIDA", "LOGIN_RECUSADO", "LOGIN_REALIZADO");
    }

    @Test
    void RF23_respostaIdenticaExistaOuNaoOEmail() throws Exception {
        var inativa = Banco.pessoa(pessoa.organizacaoId(), Perfil.ANALISTA);
        comoDono(pessoa.organizacaoId(), c -> atualizar(c, "update usuario set ativo = false where id = ?", inativa.id()));
        var orgInativa = Banco.pessoa(Banco.organizacao(), Perfil.ANALISTA);
        comoDono(orgInativa.organizacaoId(), c -> atualizar(c, "update organizacao set status = 'INATIVA'"));
        String inexistente = UUID.randomUUID() + "@exemplo.test";

        var respostas = new ArrayList<MockHttpServletResponse>();
        for (String email : List.of(pessoa.email(), inexistente, inativa.email(), orgInativa.email())) {
            respostas.add(solicitar(email, origemUnica()));
        }
        assertThat(respostas).allSatisfy(r -> {
            assertThat(r.getStatus()).isEqualTo(202);
            assertThat(r.getContentAsString()).isEmpty();
            assertThat(r.getHeaderNames()).isEqualTo(respostas.getFirst().getHeaderNames());
        });
        CaixaDeEmail.aguardar(pessoa.email(), REDEFINICAO);
        esperarSegundoPlano();
        for (String email : List.of(inexistente, inativa.email(), orgInativa.email())) {
            assertThat(CaixaDeEmail.mensagens(email, REDEFINICAO)).isEmpty();
        }
    }

    @Test
    void RF23_linkSoServeUmaVezEMotivoDaRecusaNaoAparece() throws Exception {
        String usado = pedirLink(pessoa);
        assertThat(redefinir(usado, NOVA).getStatus()).isEqualTo(204);

        var outra = Banco.pessoa(pessoa.organizacaoId(), Perfil.ANALISTA);
        String substituido = pedirLink(outra);
        solicitar(outra.email(), origemUnica());
        esperarSegundoPlano();

        var expirada = Banco.pessoa(pessoa.organizacaoId(), Perfil.ANALISTA);
        String expirado = pedirLink(expirada);
        comoDono(pessoa.organizacaoId(), c -> atualizar(c, """
                update token_redefinicao set criado_em = now() - interval '1 hour', expira_em = now() - interval '1 second'
                 where usuario_id = ?""", expirada.id()));

        var desativada = Banco.pessoa(pessoa.organizacaoId(), Perfil.ANALISTA);
        String deDesativada = pedirLink(desativada);
        comoDono(pessoa.organizacaoId(), c -> atualizar(c, "update usuario set ativo = false where id = ?", desativada.id()));

        var inventado = redefinir("inventado", NOVA);
        assertThat(inventado.getStatus()).isEqualTo(400);
        assertThat(inventado.getContentAsString()).contains("LINK_INVALIDO");
        for (String token : List.of(usado, substituido, expirado, deDesativada)) {
            assertThat(semCorrelacao(redefinir(token, "outra frase bem longa"))).isEqualTo(semCorrelacao(inventado));
        }
        assertThat(tentarLogin(pessoa.email(), NOVA, origemUnica()).getStatus()).isEqualTo(204);
    }

    @Test
    void RF23_usosSimultaneosDoLinkSoUmVence() throws Exception {
        String token = pedirLink(pessoa);
        try (var executor = Executors.newFixedThreadPool(4)) {
            var tarefas = new ArrayList<Callable<Integer>>();
            for (int i = 0; i < 4; i++) {
                String senha = "frase numero " + i + " do teste";
                tarefas.add(() -> redefinir(token, senha).getStatus());
            }
            var obtidos = new ArrayList<Integer>();
            for (var f : executor.invokeAll(tarefas)) {
                obtidos.add(f.get());
            }
            assertThat(obtidos).containsExactlyInAnyOrder(204, 400, 400, 400);
        }
    }

    @Test
    void RF23_bancoGuardaSoOHashEValidadeCurta() throws Exception {
        String token = pedirLink(pessoa);
        assertThat(Banco.consultarComoApp(pessoa.organizacaoId(), "select t::text from token_redefinicao t"))
                .hasSize(1).noneMatch(l -> l.contains(token));
        assertThat(Banco.consultarComoApp(pessoa.organizacaoId(),
                "select extract(epoch from expira_em - criado_em)::int from token_redefinicao")).containsExactly("1800");
    }

    @Test
    void RNF01_senhaFracaNaoConsomeOLink() throws Exception {
        String token = pedirLink(pessoa);
        for (String fraca : List.of("curta", "1qaz2wsx3edc", "meu cloudpath 2026", "x".repeat(129))) {
            var r = redefinir(token, fraca);
            assertThat(r.getStatus()).isEqualTo(400);
            assertThat(r.getContentAsString()).contains("DADOS_INVALIDOS", "\"campo\":\"senha\"").doesNotContain(fraca);
        }
        assertThat(redefinir(token, NOVA).getStatus()).isEqualTo(204);
    }

    @Test
    void RNF01_limiteDePedidosNaoRevelaAConta() throws Exception {
        String inexistente = UUID.randomUUID() + "@exemplo.test";
        for (String email : List.of(pessoa.email(), inexistente)) {
            for (int i = 0; i < 3; i++) {
                assertThat(solicitar(email, origemUnica()).getStatus()).isEqualTo(202);
            }
            var excedente = solicitar(email.toUpperCase(), origemUnica());
            assertThat(excedente.getStatus()).isEqualTo(429);
            assertThat(excedente.getHeader("Retry-After")).isNotNull();
        }
        String origem = origemUnica();
        for (int i = 0; i < 20; i++) {
            assertThat(solicitar(UUID.randomUUID() + "@exemplo.test", origem).getStatus()).isEqualTo(202);
        }
        assertThat(solicitar(UUID.randomUUID() + "@exemplo.test", origem).getStatus()).isEqualTo(429);
    }

    @Test
    void definirSenhaLiberaOLoginBloqueadoPorEsquecimento() throws Exception {
        String origem = origemUnica();
        for (int i = 0; i < 5; i++) {
            tentarLogin(pessoa.email(), "senha-errada", origem);
        }
        assertThat(tentarLogin(pessoa.email(), Banco.SENHA, origem).getStatus()).isEqualTo(429);
        assertThat(redefinir(pedirLink(pessoa), NOVA, origem).getStatus()).isEqualTo(204);
        assertThat(tentarLogin(pessoa.email(), NOVA, origem).getStatus()).isEqualTo(204);
    }

    @Test
    void linkUsaOEnderecoConfiguradoENaoODaRequisicao() throws Exception {
        mvc.perform(comCsrf(post("/api/auth/senha/solicitar"))
                        .header("Host", "malicioso.test").header("X-Forwarded-Host", "malicioso.test")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"" + pessoa.email() + "\"}"))
                .andExpect(status().isAccepted());
        assertThat(CaixaDeEmail.aguardar(pessoa.email(), REDEFINICAO))
                .contains(CaixaDeEmail.URL_PUBLICA + "/definir-senha#").doesNotContain("malicioso");
    }

    @Test
    void RNF01_rotasDeSenhaExigemCsrf() throws Exception {
        for (String rota : List.of("solicitar", "redefinir")) {
            mvc.perform(post("/api/auth/senha/" + rota).contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.codigo").value("CSRF_INVALIDO"));
        }
    }

    private String pedirLink(Pessoa p) throws Exception {
        assertThat(solicitar(p.email(), origemUnica()).getStatus()).isEqualTo(202);
        return CaixaDeEmail.token(CaixaDeEmail.aguardar(p.email(), REDEFINICAO));
    }

    private MockHttpServletResponse solicitar(String email, String origem) throws Exception {
        return deOrigem("/api/auth/senha/solicitar", "{\"email\":\"" + email + "\"}", origem);
    }

    private MockHttpServletResponse redefinir(String token, String senha) throws Exception {
        return redefinir(token, senha, origemUnica());
    }

    private MockHttpServletResponse redefinir(String token, String senha, String origem) throws Exception {
        return deOrigem("/api/auth/senha/redefinir",
                "{\"token\":\"" + token + "\",\"senha\":\"" + senha + "\"}", origem);
    }

    private MockHttpServletResponse deOrigem(String rota, String corpo, String origem) throws Exception {
        return mvc.perform(comCsrf(post(rota)).contentType(MediaType.APPLICATION_JSON).content(corpo).with(r -> {
            r.setRemoteAddr(origem);
            return r;
        })).andReturn().getResponse();
    }

    private void esperarSegundoPlano() throws InterruptedException {
        for (int i = 0; i < 200; i++) {
            if (segundoPlano.getActiveCount() == 0 && segundoPlano.getQueueSize() == 0) {
                return;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("Tarefas em segundo plano não terminaram");
    }
}
