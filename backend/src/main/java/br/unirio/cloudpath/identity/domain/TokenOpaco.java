package br.unirio.cloudpath.identity.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

/** Token de 256 bits. Só o hash é persistido (ADR 0004). */
public record TokenOpaco(String valor) {

    private static final SecureRandom ALEATORIO = new SecureRandom();

    public static TokenOpaco gerar() {
        byte[] bytes = new byte[32];
        ALEATORIO.nextBytes(bytes);
        return new TokenOpaco(Base64.getUrlEncoder().withoutPadding().encodeToString(bytes));
    }

    public byte[] hash() {
        try {
            return MessageDigest.getInstance("SHA-256").digest(valor.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public String toString() {
        return "TokenOpaco[oculto]";
    }
}
