package br.unirio.cloudpath.identity.application;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("cloudpath.senha")
public record SenhaProperties(
        Duration validadeConvite,
        Duration validadeRedefinicao,
        Duration janela,
        int solicitacoesPorConta,
        int solicitacoesPorOrigem) {}
