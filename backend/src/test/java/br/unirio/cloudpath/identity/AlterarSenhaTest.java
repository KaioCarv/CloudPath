package br.unirio.cloudpath.identity;

import static br.unirio.cloudpath.suporte.Banco.atualizar;
import static br.unirio.cloudpath.suporte.Banco.comoDono;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import br.unirio.cloudpath.shared.seguranca.Perfil;
import br.unirio.cloudpath.suporte.Banco;
import br.unirio.cloudpath.suporte.Banco.Pessoa;
import br.unirio.cloudpath.suporte.CaixaDeEmail;
import br.unirio.cloudpath.suporte.TesteDeApi;
import jakarta.servlet.http.Cookie;
import java.sql.SQLException;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;

/** RF23 e RNF01: troca de senha com a sessão aberta, exigindo a senha atual (ADR 0009). */
class AlterarSenhaTest extends TesteDeApi {

    private static final String NOVA = "girafa azul no telhado";
    private static final String ERRADA = "nao e a minha senha";

    private Pessoa pessoa;
    private Sessao sessao;

    @BeforeEach
    void preparar() throws Exception {
        pessoa = Banco.pessoa(Banco.organizacao(), Perfil.PESQUISADOR);
        sessao = entrar(pessoa);
    }

    @Test
    void RF23_trocaASenhaMantemQuemTrocouEEncerraAsOutrasSessoes() throws Exception {
        var outroNavegador = entrar(pessoa);

        var resposta = alterar(sessao, Banco.SENHA, NOVA);
        assertThat(resposta.getStatus()).isEqualTo(204);

        // Quem trocou continua, mas com tokens novos: os anteriores podem ter sido copiados.
        var nova = sessao(resposta);
        assertThat(eu(nova.acesso())).isEqualTo(200);
        assertThat(renovar(nova.renovacao())).isEqualTo(204);
        for (var antiga : List.of(sessao, outroNavegador)) {
            assertThat(eu(antiga.acesso())).isEqualTo(401);
            assertThat(renovar(antiga.renovacao())).isEqualTo(401);
        }
        assertThat(tentarLogin(pessoa.email(), Banco.SENHA, origemUnica()).getStatus()).isEqualTo(401);
        assertThat(tentarLogin(pessoa.email(), NOVA, origemUnica()).getStatus()).isEqualTo(204);
        assertThat(CaixaDeEmail.aguardar(pessoa.email(), "senha do CloudPath foi alterada")).doesNotContain(NOVA);
        assertThat(Banco.consultarComoApp(pessoa.organizacaoId(),
                "select ator_id || recurso_tipo || recurso_id from auditoria where acao = 'SENHA_ALTERADA'"))
                .containsExactly(pessoa.id() + "USUARIO" + pessoa.id());
    }

    @Test
    void RNF01_senhaAtualErradaNaoMudaNadaEFicaRegistrada() throws Exception {
        var resposta = alterar(sessao, ERRADA, NOVA);
        // 400, e não 401: a sessão continua válida, e o cliente não deve tentar renová-la.
        recusado(400, "DADOS_INVALIDOS", resposta);
        assertThat(resposta.getContentAsString()).contains("\"campo\":\"senhaAtual\"").doesNotContain(ERRADA, NOVA);
        assertThat(sessao(resposta)).isEqualTo(new Sessao(null, null));
        assertThat(eu(sessao.acesso())).isEqualTo(200);
        assertThat(tentarLogin(pessoa.email(), Banco.SENHA, origemUnica()).getStatus()).isEqualTo(204);
        assertThat(Banco.acoesAuditadas(pessoa.organizacaoId()))
                .contains("ALTERACAO_DE_SENHA_RECUSADA").doesNotContain("SENHA_ALTERADA");
    }

    @Test
    void RNF01_tentativasDeSenhaAtualTemOMesmoLimiteDoLogin() throws Exception {
        String origem = origemUnica();
        // As falhas de login e de troca se somam: a troca não oferece tentativas a mais para adivinhar a senha.
        for (int i = 0; i < 2; i++) {
            assertThat(tentarLogin(pessoa.email(), ERRADA, origem).getStatus()).isEqualTo(401);
        }
        for (int i = 0; i < 3; i++) {
            assertThat(alterar(sessao, ERRADA, NOVA, origem).getStatus()).isEqualTo(400);
        }
        var excedente = alterar(sessao, Banco.SENHA, NOVA, origem);
        recusado(429, "MUITAS_TENTATIVAS", excedente);
        assertThat(excedente.getHeader("Retry-After")).isNotNull();
        assertThat(tentarLogin(pessoa.email(), Banco.SENHA, origem).getStatus()).isEqualTo(429);
        assertThat(Banco.acoesAuditadas(pessoa.organizacaoId())).doesNotContain("SENHA_ALTERADA");
    }

    @Test
    void RNF01_novaSenhaSegueAPoliticaENaoGastaTentativa() throws Exception {
        String origem = origemUnica();
        var fracas = List.of("curta", "1qaz2wsx3edc", "meu cloudpath 2026", "x".repeat(129), Banco.SENHA, "y".repeat(12));
        for (String fraca : fracas) {
            var r = alterar(sessao, Banco.SENHA, fraca, origem);
            recusado(400, "DADOS_INVALIDOS", r);
            assertThat(r.getContentAsString()).contains("\"campo\":\"senha\"").doesNotContain("\"" + fraca + "\"");
        }
        assertThat(alterar(sessao, Banco.SENHA, NOVA, origem).getStatus()).isEqualTo(204);
    }

    @Test
    void RNF01_politicaSoRespondeAQuemProvouASenhaAtual() throws Exception {
        var r = alterar(sessao, ERRADA, "1qaz2wsx3edc");
        recusado(400, "DADOS_INVALIDOS", r);
        assertThat(r.getContentAsString()).contains("\"campo\":\"senhaAtual\"").doesNotContain("\"campo\":\"senha\"");
    }

    @Test
    void RF23_linkPendenteDeixaDeValer() throws Exception {
        assertThat(enviar(HttpMethod.POST, "/api/auth/senha/solicitar", "{\"email\":\"" + pessoa.email() + "\"}")
                .getStatus()).isEqualTo(202);
        String token = CaixaDeEmail.token(CaixaDeEmail.aguardar(pessoa.email(), SenhaTest.REDEFINICAO));
        assertThat(alterar(sessao, Banco.SENHA, NOVA).getStatus()).isEqualTo(204);
        recusado(400, "LINK_INVALIDO", enviar(HttpMethod.POST, "/api/auth/senha/redefinir",
                "{\"token\":\"" + token + "\",\"senha\":\"outra frase bem longa\"}"));
        assertThat(tentarLogin(pessoa.email(), NOVA, origemUnica()).getStatus()).isEqualTo(204);
    }

    @Test
    void RF23_trocasSimultaneasSoUmaVence() throws Exception {
        var outra = entrar(pessoa);
        var codigos = simultaneos(
                () -> alterar(sessao, Banco.SENHA, NOVA),
                () -> alterar(outra, Banco.SENHA, "outra frase bem longa"));
        assertThat(codigos).containsOnlyOnce(204);
        // Quem perde vê a sessão encerrada ou, se chegou depois, a senha atual já trocada.
        assertThat(codigos).filteredOn(c -> c != 204).hasSize(1).allMatch(c -> c == 401 || c == 400);
        assertThat(Banco.consultarComoApp(pessoa.organizacaoId(),
                "select count(distinct familia_id) from sessao where revogada_em is null")).containsExactly("1");
    }

    @Test
    void RNF01_senhaTrocadaDuranteAConferenciaNaoESobrescrita() throws Exception {
        // Outra transação já trocou a senha e ainda não confirmou: a troca espera por ela e desiste.
        try (var executor = java.util.concurrent.Executors.newSingleThreadExecutor()) {
            var futuro = comoDono(pessoa.organizacaoId(), c -> {
                atualizar(c, "update usuario set senha_hash = 'trocada' where id = ?", pessoa.id());
                var f = executor.submit(() -> alterar(sessao, Banco.SENHA, NOVA));
                Banco.esperarBloqueio(c);
                return f;
            });
            recusado(401, "NAO_AUTENTICADO", futuro.get());
        }
        assertThat(hash()).isEqualTo("trocada");
    }

    @Test
    void RF23_soMudaASenhaDaPropriaConta() throws Exception {
        var colega = Banco.pessoa(pessoa.organizacaoId(), Perfil.PESQUISADOR);
        var sessaoColega = entrar(colega);
        assertThat(alterar(sessao, Banco.SENHA, NOVA).getStatus()).isEqualTo(204);
        assertThat(eu(sessaoColega.acesso())).isEqualTo(200);
        assertThat(tentarLogin(colega.email(), Banco.SENHA, origemUnica()).getStatus()).isEqualTo(204);
    }

    @Test
    void RNF01_exigeSessaoECsrf() throws Exception {
        String corpo = corpo(Banco.SENHA, NOVA);
        recusado(401, "NAO_AUTENTICADO", enviar(HttpMethod.POST, "/api/auth/senha/alterar", corpo));
        recusado(403, "CSRF_INVALIDO", mvc.perform(post("/api/auth/senha/alterar").cookie(sessao.acesso())
                .contentType(MediaType.APPLICATION_JSON).content(corpo)).andReturn().getResponse());
        assertThat(tentarLogin(pessoa.email(), Banco.SENHA, origemUnica()).getStatus()).isEqualTo(204);
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void RNF10_senhasNaoAparecemNoLogNemNoBanco(CapturedOutput saida) throws Exception {
        alterar(sessao, ERRADA, NOVA);
        alterar(sessao, Banco.SENHA, NOVA);
        CaixaDeEmail.aguardar(pessoa.email(), "senha do CloudPath foi alterada");
        assertThat(saida.getAll()).doesNotContain(ERRADA, NOVA, Banco.SENHA, pessoa.email());
        assertThat(hash()).startsWith("$argon2id$");
    }

    private String hash() throws SQLException {
        return Banco.consultarComoApp(pessoa.organizacaoId(), "select senha_hash from usuario where id = ?", pessoa.id())
                .getFirst();
    }

    private int eu(Cookie acesso) throws Exception {
        return enviar(HttpMethod.GET, "/api/auth/me", "", acesso).getStatus();
    }

    private int renovar(Cookie renovacao) throws Exception {
        return enviar(HttpMethod.POST, "/api/auth/refresh", "", renovacao).getStatus();
    }

    private MockHttpServletResponse alterar(Sessao s, String atual, String nova) throws Exception {
        return alterar(s, atual, nova, origemUnica());
    }

    private MockHttpServletResponse alterar(Sessao s, String atual, String nova, String origem) throws Exception {
        return mvc.perform(comCsrf(post("/api/auth/senha/alterar")).cookie(s.acesso(), s.renovacao())
                .contentType(MediaType.APPLICATION_JSON).content(corpo(atual, nova)).with(r -> {
                    r.setRemoteAddr(origem);
                    return r;
                })).andReturn().getResponse();
    }

    private static String corpo(String atual, String nova) {
        return "{\"senhaAtual\":\"" + atual + "\",\"senha\":\"" + nova + "\"}";
    }
}
