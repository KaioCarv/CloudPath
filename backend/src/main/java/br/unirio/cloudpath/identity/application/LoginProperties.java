package br.unirio.cloudpath.identity.application;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("cloudpath.login")
public record LoginProperties(
        Duration janela, int tentativasPorContaEOrigem, int tentativasPorConta, int tentativasPorOrigem) {}
