package br.unirio.cloudpath.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.unirio.cloudpath.shared.seguranca.Perfil;
import br.unirio.cloudpath.suporte.Banco;
import br.unirio.cloudpath.suporte.TesteDeApi;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.TestPropertySource;

/** Servidor SMTP fora do ar: quem administra é avisado e o restante continua funcionando. */
@TestPropertySource(properties = {"spring.mail.host=127.0.0.1", "spring.mail.port=1"})
@ExtendWith(OutputCaptureExtension.class)
class EmailIndisponivelTest extends TesteDeApi {

    @Test
    void falhaDeEnvioEInformadaSemPerderOUsuarioNemExporOEndereco(CapturedOutput saida) throws Exception {
        UUID org = Banco.organizacao();
        var acesso = entrar(Banco.pessoa(org, Perfil.ADMINISTRADOR)).acesso();
        String email = UUID.randomUUID() + "@exemplo.test";

        var criado = enviar(POST, "/api/usuarios",
                "{\"nome\":\"Nova\",\"email\":\"" + email + "\",\"perfis\":[\"ANALISTA\"]}", acesso);
        assertThat(criado.getStatus()).isEqualTo(201);
        assertThat(criado.getContentAsString()).contains("\"conviteEnviado\":false");

        String id = Banco.consultarComoApp(org, "select id from usuario where email = ?", email).getFirst();
        var reenvio = enviar(POST, "/api/usuarios/" + id + "/convite", "", acesso);
        assertThat(reenvio.getStatus()).isEqualTo(503);
        assertThat(reenvio.getContentAsString()).contains("EMAIL_NAO_ENVIADO");

        assertThat(enviar(POST, "/api/auth/senha/solicitar", "{\"email\":\"" + email + "\"}").getStatus()).isEqualTo(202);
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        assertThat(saida.getAll()).contains("Falha ao enviar e-mail").doesNotContain(email);
    }
}
