package br.unirio.cloudpath.retention.application;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.LocalTime;
import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Prazos da D10 e da D15, em dias. Os mínimos são os mesmos que o banco impõe: valor menor impede a API de iniciar.
 *
 * @param horario a partir de quando a limpeza do dia pode ser feita, no fuso indicado
 */
@Validated
@ConfigurationProperties("cloudpath.retencao")
public record RetencaoProperties(
        boolean habilitada,
        @NotNull LocalTime horario,
        @NotNull ZoneId fuso,
        @Min(30) int auditoriaDias,
        @Min(1) int sessaoDias,
        @Min(7) int sistemaExcluidoDias,
        @Min(1) int linkSenhaDias) {}
