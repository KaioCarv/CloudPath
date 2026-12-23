package br.unirio.cloudpath.identity.application;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("cloudpath.sessao")
public record SessaoProperties(Duration duracaoAcesso, Duration duracaoFamilia, Duration toleranciaReuso) {}
