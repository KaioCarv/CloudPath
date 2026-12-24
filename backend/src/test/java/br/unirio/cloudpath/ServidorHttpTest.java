package br.unirio.cloudpath;

import static org.assertj.core.api.Assertions.assertThat;

import br.unirio.cloudpath.shared.seguranca.Perfil;
import br.unirio.cloudpath.suporte.Banco;
import br.unirio.cloudpath.suporte.TesteDeApi;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** RNF13: o que só ocorre no servidor HTTP real, pois o MockMvc não passa pelo Tomcat. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ServidorHttpTest extends TesteDeApi {

    @LocalServerPort
    int porta;

    @ParameterizedTest
    @ValueSource(strings = {"?=", "?=&page=0&size=20", "?nome=%zz"})
    void consultaMalformadaRecebe400(String consulta) throws Exception {
        var acesso = entrar(Banco.pessoa(Banco.organizacao(), Perfil.ANALISTA)).acesso();
        String requisicao = "GET /api/sistemas" + consulta + " HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n"
                + "Cookie: " + acesso.getName() + "=" + acesso.getValue() + "\r\n\r\n";
        // Socket direto, porque os clientes HTTP recusam ou corrigem a sequência %zz.
        try (var socket = new Socket("localhost", porta)) {
            socket.getOutputStream().write(requisicao.getBytes(StandardCharsets.US_ASCII));
            String resposta = new String(socket.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            assertThat(resposta).startsWith("HTTP/1.1 400").contains("REQUISICAO_INVALIDA")
                    .doesNotContain("Exception", "tomcat");
        }
    }
}
