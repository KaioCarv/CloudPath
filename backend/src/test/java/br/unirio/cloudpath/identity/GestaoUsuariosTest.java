package br.unirio.cloudpath.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.PATCH;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;

import br.unirio.cloudpath.shared.seguranca.Perfil;
import br.unirio.cloudpath.suporte.Banco;
import br.unirio.cloudpath.suporte.Banco.Pessoa;
import br.unirio.cloudpath.suporte.CaixaDeEmail;
import br.unirio.cloudpath.suporte.TesteDeApi;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** RF23: criação, edição, desativação e convite. */
class GestaoUsuariosTest extends TesteDeApi {

    private static final String CONVITE = "Seu acesso ao CloudPath";
    private static final String SENHA = "girafa azul no telhado";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private UUID org;
    private Pessoa admin;
    private Cookie acesso;

    @BeforeEach
    void preparar() throws Exception {
        org = Banco.organizacao();
        admin = Banco.pessoa(org, "Administradora", Perfil.ADMINISTRADOR);
        acesso = entrar(admin).acesso();
    }

    @Test
    void RF23_criaConvidaEPessoaDefineASenha() throws Exception {
        String email = UUID.randomUUID() + "@exemplo.test";
        // A organização do corpo é ignorada: vale a da sessão.
        var r = enviar(POST, "/api/usuarios", """
                {"nome":"  Nova Pessoa ","email":"%s","perfis":["GESTOR","ANALISTA"],"organizacaoId":"%s"}
                """.formatted(email.toUpperCase(), Banco.organizacao()), acesso);
        assertThat(r.getStatus()).isEqualTo(201);
        JsonNode corpo = JSON.readTree(r.getContentAsString());
        assertThat(corpo.get("conviteEnviado").asBoolean()).isTrue();
        var usuario = corpo.get("usuario");
        assertThat(usuario.get("nome").asString()).isEqualTo("Nova Pessoa");
        assertThat(usuario.get("email").asString()).isEqualTo(email);
        assertThat(usuario.get("perfis").toString()).isEqualTo("[\"ANALISTA\",\"GESTOR\"]");
        assertThat(usuario.get("senhaDefinida").asBoolean()).isFalse();
        assertThat(Banco.consultarComoApp(org, "select organizacao_id from usuario where email = ?", email))
                .containsExactly(org.toString());

        String texto = CaixaDeEmail.aguardar(email, CONVITE);
        assertThat(texto).contains("Organização sintética " + org, "24 horas");
        assertThat(definirSenha(CaixaDeEmail.token(texto)).getStatus()).isEqualTo(204);
        assertThat(tentarLogin(email, SENHA, origemUnica()).getStatus()).isEqualTo(204);
        assertThat(Banco.acoesAuditadas(org)).containsExactlyInAnyOrder(
                "LOGIN_REALIZADO", "USUARIO_CRIADO", "CONVITE_GERADO", "SENHA_DEFINIDA", "LOGIN_REALIZADO");
    }

    @Test
    void emailEUnicoEntreOrganizacoesSemDistinguirMaiusculas() throws Exception {
        var alheia = Banco.pessoa(Banco.organizacao(), Perfil.ANALISTA);
        for (String email : List.of(admin.email(), alheia.email().toUpperCase())) {
            var r = criar("Alguém", email);
            assertThat(r.getStatus()).isEqualTo(409);
            assertThat(r.getContentAsString()).contains("EMAIL_EM_USO");
        }
        var pessoa = Banco.pessoa(org, Perfil.ANALISTA);
        var r = alterar(pessoa.id(), 0, "\"email\":\"" + alheia.email() + "\"");
        assertThat(r.getStatus()).isEqualTo(409);
        assertThat(Banco.acoesAuditadas(org)).containsExactly("LOGIN_REALIZADO");
    }

    @Test
    void validaCamposNoBackend() throws Exception {
        var r = enviar(POST, "/api/usuarios", "{\"nome\":\" \",\"email\":\"sem-arroba\",\"perfis\":[]}", acesso);
        assertThat(r.getStatus()).isEqualTo(400);
        assertThat(r.getContentAsString()).contains("\"campo\":\"nome\"", "\"campo\":\"email\"", "\"campo\":\"perfis\"");
        for (String nome : List.of("com\\nquebra", "\\u2003", "x".repeat(161))) {
            assertThat(criar(nome, "a@exemplo.test").getStatus()).as(nome).isEqualTo(400);
        }
        for (String email : List.of("ação@exemplo.test", "a@exemplo.test, b@exemplo.test", "a@exemplo.test'", "a@[127.0.0.1]",
                "(comentario)a@exemplo.test", "zj{@5885*7891}zj")) {
            assertThat(criar("Nome", email).getStatus()).as(email).isEqualTo(400);
        }
        UUID id = Banco.pessoa(org, Perfil.ANALISTA).id();
        for (String campo : List.of("\"perfis\":[]", "\"perfis\":[null]", "\"perfis\":[\"DONO\"]", "\"nome\":\"\"")) {
            assertThat(alterar(id, 0, campo).getStatus()).as(campo).isEqualTo(400);
        }
        assertThat(enviar(PATCH, "/api/usuarios/" + id, "{\"nome\":\"Sem versão\"}", acesso).getStatus()).isEqualTo(400);
    }

    @Test
    void mudancaDePerfilValeNaSessaoAberta() throws Exception {
        var outra = Banco.pessoa(org, Perfil.ADMINISTRADOR, Perfil.GESTOR);
        var dela = entrar(outra).acesso();
        assertThat(status("/api/usuarios", dela)).isEqualTo(200);
        var r = alterar(outra.id(), 0, "\"perfis\":[\"GESTOR\",\"ANALISTA\"]");
        assertThat(r.getStatus()).isEqualTo(200);
        assertThat(r.getContentAsString()).contains("[\"ANALISTA\",\"GESTOR\"]", "\"versao\":1");
        assertThat(status("/api/usuarios", dela)).isEqualTo(403);
        assertThat(status("/api/auth/me", dela)).isEqualTo(200);
        assertThat(Banco.acoesAuditadas(org)).contains("USUARIO_PERFIS_ALTERADOS");
    }

    @Test
    void RF23_desativacaoEncerraSessoesEReativacaoNaoAsRestaura() throws Exception {
        var outra = Banco.pessoa(org, Perfil.ANALISTA);
        var dela = entrar(outra);
        assertThat(alterar(outra.id(), 0, "\"ativo\":false").getStatus()).isEqualTo(200);
        assertThat(status("/api/auth/me", dela.acesso())).isEqualTo(401);
        assertThat(alterar(outra.id(), 1, "\"ativo\":true").getStatus()).isEqualTo(200);
        assertThat(status("/api/auth/me", dela.acesso())).isEqualTo(401);
        assertThat(enviar(POST, "/api/auth/refresh", "", dela.renovacao()).getStatus()).isEqualTo(401);
        assertThat(tentarLogin(outra.email(), Banco.SENHA, origemUnica()).getStatus()).isEqualTo(204);
        assertThat(Banco.acoesAuditadas(org)).contains("USUARIO_DESATIVADO", "USUARIO_REATIVADO");
    }

    @Test
    void versaoDivergenteEEdicaoSimultaneaRetornam409() throws Exception {
        UUID id = Banco.pessoa(org, Perfil.ANALISTA).id();
        try (var executor = Executors.newFixedThreadPool(2)) {
            var futuros = executor.invokeAll(List.<Callable<Integer>>of(
                    () -> alterar(id, 0, "\"nome\":\"Primeira\"").getStatus(),
                    () -> alterar(id, 0, "\"nome\":\"Segunda\"").getStatus()));
            assertThat(List.of(futuros.get(0).get(), futuros.get(1).get())).containsExactlyInAnyOrder(200, 409);
        }
        assertThat(alterar(id, 0, "\"nome\":\"Terceira\"").getContentAsString()).contains("CONFLITO_DE_VERSAO");
    }

    @Test
    void alteracaoSemMudancaNaoGeraVersaoNemAuditoria() throws Exception {
        var r = alterar(admin.id(), 0, "\"nome\":\" Administradora \",\"ativo\":true,\"perfis\":[\"ADMINISTRADOR\"]");
        assertThat(r.getStatus()).isEqualTo(200);
        assertThat(r.getContentAsString()).contains("\"versao\":0");
        assertThat(Banco.acoesAuditadas(org)).containsExactly("LOGIN_REALIZADO");
    }

    @Test
    void organizacaoNaoFicaSemAdministrador() throws Exception {
        // Quem ainda não definiu a senha não consegue administrar, e por isso não conta.
        Banco.pessoaSemSenha(org, Perfil.ADMINISTRADOR);
        for (String mudanca : List.of("\"ativo\":false", "\"perfis\":[\"GESTOR\"]")) {
            var r = alterar(admin.id(), 0, mudanca);
            assertThat(r.getStatus()).isEqualTo(409);
            assertThat(r.getContentAsString()).contains("ULTIMO_ADMINISTRADOR");
        }
        assertThat(status("/api/usuarios", acesso)).isEqualTo(200);
        Banco.pessoa(org, Perfil.ADMINISTRADOR);
        assertThat(alterar(admin.id(), 0, "\"perfis\":[\"GESTOR\"]").getStatus()).isEqualTo(200);
    }

    @Test
    void administradoresNaoSeDesativamMutuamenteAoMesmoTempo() throws Exception {
        var outro = Banco.pessoa(org, Perfil.ADMINISTRADOR);
        var dele = entrar(outro).acesso();
        try (var executor = Executors.newFixedThreadPool(2)) {
            executor.invokeAll(List.<Callable<Integer>>of(
                    () -> alterar(outro.id(), 0, "\"ativo\":false").getStatus(),
                    () -> enviar(PATCH, "/api/usuarios/" + admin.id(), "{\"versao\":0,\"ativo\":false}", dele).getStatus()));
        }
        assertThat(Banco.consultarComoApp(org, "select count(*) from usuario where ativo")).containsExactly("1");
    }

    @Test
    void trocaDeEmailAvisaOEnderecoAnteriorEInvalidaLinks() throws Exception {
        var pessoa = Banco.pessoa(org, Perfil.ANALISTA);
        enviar(POST, "/api/auth/senha/solicitar", "{\"email\":\"" + pessoa.email() + "\"}");
        String token = CaixaDeEmail.token(CaixaDeEmail.aguardar(pessoa.email(), SenhaTest.REDEFINICAO));
        String novo = UUID.randomUUID() + "@exemplo.test";
        assertThat(alterar(pessoa.id(), 0, "\"email\":\"" + novo + "\"").getStatus()).isEqualTo(200);
        assertThat(CaixaDeEmail.aguardar(pessoa.email(), "conta no CloudPath foi alterado")).doesNotContain(novo);
        assertThat(definirSenha(token).getContentAsString()).contains("LINK_INVALIDO");
        assertThat(tentarLogin(pessoa.email(), Banco.SENHA, origemUnica()).getStatus()).isEqualTo(401);
        assertThat(tentarLogin(novo, Banco.SENHA, origemUnica()).getStatus()).isEqualTo(204);
    }

    @Test
    void RF23_reenvioInvalidaOConviteAnterior() throws Exception {
        var pendente = Banco.pessoaSemSenha(org, Perfil.ANALISTA);
        String rota = "/api/usuarios/" + pendente.id() + "/convite";
        assertThat(enviar(POST, rota, "", acesso).getStatus()).isEqualTo(204);
        String primeiro = CaixaDeEmail.token(CaixaDeEmail.aguardar(pendente.email(), CONVITE));
        assertThat(enviar(POST, rota, "", acesso).getStatus()).isEqualTo(204);
        var tokens = CaixaDeEmail.mensagens(pendente.email(), CONVITE).stream().map(CaixaDeEmail::token).toList();
        assertThat(tokens).hasSize(2).contains(primeiro);
        assertThat(definirSenha(primeiro).getStatus()).isEqualTo(400);
        String segundo = tokens.stream().filter(t -> !t.equals(primeiro)).findFirst().orElseThrow();
        assertThat(definirSenha(segundo).getStatus()).isEqualTo(204);
        assertThat(enviar(POST, rota, "", acesso).getContentAsString()).contains("CONVITE_NAO_APLICAVEL");
    }

    @Test
    void conviteDeDesativadoERecusadoEOPendenteDeixaDeValer() throws Exception {
        var pendente = Banco.pessoaSemSenha(org, Perfil.ANALISTA);
        String rota = "/api/usuarios/" + pendente.id() + "/convite";
        enviar(POST, rota, "", acesso);
        String token = CaixaDeEmail.token(CaixaDeEmail.aguardar(pendente.email(), CONVITE));
        assertThat(alterar(pendente.id(), 0, "\"ativo\":false").getStatus()).isEqualTo(200);
        assertThat(enviar(POST, rota, "", acesso).getStatus()).isEqualTo(409);
        assertThat(alterar(pendente.id(), 1, "\"ativo\":true").getStatus()).isEqualTo(200);
        assertThat(definirSenha(token).getContentAsString()).contains("LINK_INVALIDO");
    }

    @Test
    void escritaSemCsrfERejeitada() throws Exception {
        var r = mvc.perform(patch("/api/usuarios/" + admin.id()).cookie(acesso)).andReturn().getResponse();
        assertThat(r.getStatus()).isEqualTo(403);
        assertThat(r.getContentAsString()).contains("CSRF_INVALIDO");
    }

    private MockHttpServletResponse criar(String nome, String email) throws Exception {
        return enviar(POST, "/api/usuarios",
                "{\"nome\":\"" + nome + "\",\"email\":\"" + email + "\",\"perfis\":[\"ANALISTA\"]}", acesso);
    }

    private MockHttpServletResponse alterar(UUID id, long versao, String campos) throws Exception {
        return enviar(PATCH, "/api/usuarios/" + id, "{\"versao\":" + versao + "," + campos + "}", acesso);
    }

    private MockHttpServletResponse definirSenha(String token) throws Exception {
        return enviar(POST, "/api/auth/senha/redefinir", "{\"token\":\"" + token + "\",\"senha\":\"" + SENHA + "\"}");
    }

    private int status(String rota, Cookie cookie) throws Exception {
        return mvc.perform(get(rota).cookie(cookie)).andReturn().getResponse().getStatus();
    }
}
