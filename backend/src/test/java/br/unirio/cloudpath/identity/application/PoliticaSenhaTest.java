package br.unirio.cloudpath.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.unirio.cloudpath.shared.web.DadosInvalidosException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ClassPathResource;

@Tag("unitario")
class PoliticaSenhaTest {

    private final PoliticaSenha politica = new PoliticaSenha();

    @ParameterizedTest
    @ValueSource(strings = {
        "1qaz2wsx3edc", "1QAZ2wsx3EDC", "aaaaaaaaaaaaaa", "              ", "meu-CloudPath-2026", "xx-Fulana.Silva-99"})
    void RNF01_recusaSenhaPrevisivel(String senha) {
        assertThatThrownBy(() -> politica.exigir(senha, "fulana.silva@exemplo.test"))
                .isInstanceOf(DadosInvalidosException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"girafa azul no telhado", "kT9#vPq2!mZx", "ana gosta de pão às 7"})
    void aceitaFraseESenhaAleatoria(String senha) {
        // "ana" é curto demais para ser tratado como referência ao e-mail.
        assertThatCode(() -> politica.exigir(senha, "ana@exemplo.test")).doesNotThrowAnyException();
    }

    @Test
    void listaCobreOMinimoDoAsvsENaoTemEntradaInutil() throws Exception {
        var linhas = new ClassPathResource("senhas-comuns.txt").getContentAsString(StandardCharsets.UTF_8)
                .lines().filter(l -> !l.startsWith("#")).toList();
        assertThat(linhas).hasSizeGreaterThanOrEqualTo(3000).doesNotHaveDuplicates()
                .allMatch(l -> l.length() >= 12 && l.equals(l.toLowerCase()));
    }
}
