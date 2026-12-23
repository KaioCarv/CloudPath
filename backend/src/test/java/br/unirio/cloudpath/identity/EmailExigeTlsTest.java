package br.unirio.cloudpath.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.POST;

import br.unirio.cloudpath.shared.seguranca.Perfil;
import br.unirio.cloudpath.suporte.Banco;
import br.unirio.cloudpath.suporte.CaixaDeEmail;
import br.unirio.cloudpath.suporte.TesteDeApi;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

/** Valor padrão fora do desenvolvimento: servidor sem STARTTLS não recebe o link em texto aberto. */
@TestPropertySource(properties = "CLOUDPATH_SMTP_EXIGIR_TLS=true")
class EmailExigeTlsTest extends TesteDeApi {

    @Test
    void RNF01_naoEnviaLinkSemTls() throws Exception {
        var acesso = entrar(Banco.pessoa(Banco.organizacao(), Perfil.ADMINISTRADOR)).acesso();
        String email = UUID.randomUUID() + "@exemplo.test";
        var r = enviar(POST, "/api/usuarios",
                "{\"nome\":\"Nova\",\"email\":\"" + email + "\",\"perfis\":[\"ANALISTA\"]}", acesso);
        assertThat(r.getStatus()).isEqualTo(201);
        assertThat(r.getContentAsString()).contains("\"conviteEnviado\":false");
        assertThat(CaixaDeEmail.mensagens(email, "CloudPath")).isEmpty();
    }
}
