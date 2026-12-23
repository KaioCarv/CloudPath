package br.unirio.cloudpath.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Base64;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("unitario")
class TokenOpacoTest {

    @Test
    void tem256BitsENaoSeRepete() {
        var tokens = IntStream.range(0, 1000).mapToObj(i -> TokenOpaco.gerar().valor()).collect(Collectors.toSet());
        assertThat(tokens).hasSize(1000).allSatisfy(t -> assertThat(Base64.getUrlDecoder().decode(t)).hasSize(32));
    }

    @Test
    void hashEEstavelENaoExpoeOValor() {
        var token = TokenOpaco.gerar();
        assertThat(token.hash()).hasSize(32).isEqualTo(new TokenOpaco(token.valor()).hash());
        assertThat(token.toString()).doesNotContain(token.valor());
    }
}
