package br.unirio.cloudpath.identity.application;

import br.unirio.cloudpath.shared.web.DadosInvalidosException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/** Bloqueio de senhas previsíveis (RNF01). O tamanho é validado no DTO. */
@Component
class PoliticaSenha {

    private static final String PRODUTO = "cloudpath";
    private static final int MENOR_NOME_VERIFICADO = 4;

    private final Set<String> comuns;

    PoliticaSenha() {
        try {
            comuns = new ClassPathResource("senhas-comuns.txt")
                    .getContentAsString(StandardCharsets.UTF_8)
                    .lines().filter(l -> !l.startsWith("#")).collect(Collectors.toUnmodifiableSet());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    void exigir(String senha, String email) {
        String minuscula = senha.toLowerCase(Locale.ROOT);
        String nomeDoEmail = email.substring(0, email.lastIndexOf('@'));
        if (senha.isBlank() || comuns.contains(minuscula) || minuscula.chars().distinct().count() == 1) {
            recusar("é muito comum. Escolha outra");
        }
        if (minuscula.contains(PRODUTO)
                || nomeDoEmail.length() >= MENOR_NOME_VERIFICADO && minuscula.contains(nomeDoEmail)) {
            recusar("não deve conter o seu e-mail nem o nome do CloudPath");
        }
    }

    private static void recusar(String mensagem) {
        throw new DadosInvalidosException("senha", mensagem);
    }
}
