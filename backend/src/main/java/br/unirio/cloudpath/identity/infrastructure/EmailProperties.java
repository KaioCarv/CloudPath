package br.unirio.cloudpath.identity.infrastructure;

import java.net.URI;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("cloudpath.email")
public record EmailProperties(String remetente, URI urlPublica) {}
