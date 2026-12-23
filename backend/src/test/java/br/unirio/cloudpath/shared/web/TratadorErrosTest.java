package br.unirio.cloudpath.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.ProblemDetail;

@Tag("unitario")
class TratadorErrosTest {

    @Test
    void falhaInesperadaNaoExpoeDetalhes() {
        var resposta = new TratadorErros().inesperada(new IllegalStateException("segredo interno"));
        assertThat(resposta.getStatusCode().value()).isEqualTo(500);
        var problema = (ProblemDetail) resposta.getBody();
        assertThat(problema).isNotNull();
        assertThat(problema.getProperties()).containsEntry("codigo", "ERRO_INTERNO");
        assertThat(problema.toString()).doesNotContain("segredo", "IllegalState");
    }
}
