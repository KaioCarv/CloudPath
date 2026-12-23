package br.unirio.cloudpath.suporte;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.stream.StreamSupport;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Servidor SMTP real de teste (Mailpit), consultado pela API HTTP dele. */
public final class CaixaDeEmail {

    public static final String URL_PUBLICA = "https://cloudpath.test";
    private static final String LINK = URL_PUBLICA + "/definir-senha#";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final HttpClient HTTP = HttpClient.newHttpClient();

    @SuppressWarnings("resource")
    private static final GenericContainer<?> CONTEINER = new GenericContainer<>("axllent/mailpit:v1.35.1")
            .withExposedPorts(1025, 8025)
            .waitingFor(Wait.forHttp("/readyz").forPort(8025));

    static {
        CONTEINER.start();
        System.setProperty("CLOUDPATH_SMTP_HOST", CONTEINER.getHost());
        System.setProperty("CLOUDPATH_SMTP_PORTA", CONTEINER.getMappedPort(1025).toString());
        System.setProperty("CLOUDPATH_SMTP_EXIGIR_TLS", "false");
        System.setProperty("CLOUDPATH_EMAIL_REMETENTE", "CloudPath <nao-responda@cloudpath.test>");
        System.setProperty("CLOUDPATH_URL_PUBLICA", URL_PUBLICA);
    }

    private CaixaDeEmail() {}

    public static void iniciar() {
        // Carrega a classe e, com ela, o contêiner.
    }

    /** Textos das mensagens recebidas pelo endereço com o assunto dado, da mais nova para a mais antiga. */
    public static List<String> mensagens(String para, String assunto) throws Exception {
        String consulta = "to:\"" + para + "\" subject:\"" + assunto + "\"";
        JsonNode achadas = obter("/api/v1/search?query=" + URLEncoder.encode(consulta, StandardCharsets.UTF_8))
                .get("messages");
        var ids = StreamSupport.stream(achadas.spliterator(), false).map(m -> m.get("ID").asString()).toList();
        var textos = new java.util.ArrayList<String>();
        for (String id : ids) {
            textos.add(obter("/api/v1/message/" + id).get("Text").asString());
        }
        return textos;
    }

    /** Espera, porque parte dos envios ocorre em segundo plano. */
    public static String aguardar(String para, String assunto) throws Exception {
        Instant limite = Instant.now().plus(Duration.ofSeconds(10));
        while (Instant.now().isBefore(limite)) {
            var recebidas = mensagens(para, assunto);
            if (!recebidas.isEmpty()) {
                return recebidas.getFirst();
            }
            Thread.sleep(50);
        }
        throw new AssertionError("Mensagem não recebida: " + assunto);
    }

    public static String token(String texto) {
        String linha = texto.lines().filter(l -> l.startsWith(LINK)).findFirst()
                .orElseThrow(() -> new AssertionError("Sem link no texto: " + texto));
        return linha.substring(LINK.length()).strip();
    }

    private static JsonNode obter(String caminho) throws IOException, InterruptedException {
        var uri = URI.create("http://" + CONTEINER.getHost() + ":" + CONTEINER.getMappedPort(8025) + caminho);
        return JSON.readTree(HTTP.send(HttpRequest.newBuilder(uri).build(), HttpResponse.BodyHandlers.ofString()).body());
    }
}
