package br.unirio.cloudpath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.unirio.cloudpath.suporte.TesteDeApi;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.json.JsonMapper;

/** O contrato versionado precisa corresponder à API. Atualize com -Datualizar.contrato=true. */
@TestPropertySource(properties = "springdoc.api-docs.enabled=true")
class ContratoOpenApiTest extends TesteDeApi {

    private static final Path CONTRATO = Path.of("../docs/api/openapi.json");

    @Test
    void RNF08_contratoVersionadoEstaAtualizado() throws Exception {
        var json = JsonMapper.builder().build();
        var atual = json.readTree(mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        if (Boolean.getBoolean("atualizar.contrato")) {
            Files.writeString(CONTRATO, json.writerWithDefaultPrettyPrinter()
                    .writeValueAsString(atual).replace("\r\n", "\n") + "\n");
        }
        assertThat(CONTRATO).exists();
        assertThat(json.readTree(Files.readString(CONTRATO))).isEqualTo(atual);
    }
}
