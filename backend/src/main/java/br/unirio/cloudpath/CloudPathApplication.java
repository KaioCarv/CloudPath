package br.unirio.cloudpath;

import java.time.Clock;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
@ConfigurationPropertiesScan
public class CloudPathApplication {

    public static void main(String[] args) {
        SpringApplication.run(CloudPathApplication.class, args);
    }

    /** Em microssegundos, a precisão do PostgreSQL: o horário devolvido é sempre igual ao gravado. */
    @Bean
    Clock clock() {
        return Clock.tick(Clock.systemUTC(), Duration.of(1, ChronoUnit.MICROS));
    }
}
