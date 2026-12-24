package br.unirio.cloudpath.retention.infrastructure;

import br.unirio.cloudpath.retention.application.RetencaoService;
import br.unirio.cloudpath.shared.web.CorrelacaoFilter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Verifica a cada 15 minutos se falta a limpeza do dia. Assim, ela também ocorre quando a API estava desligada no
 * horário previsto, e uma falha é tentada de novo.
 */
@Configuration
@EnableScheduling
@ConditionalOnBooleanProperty("cloudpath.retencao.habilitada")
class AgendadorRetencao {

    private final RetencaoService retencao;

    AgendadorRetencao(RetencaoService retencao) {
        this.retencao = retencao;
    }

    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT15M")
    void verificar() {
        CorrelacaoFilter.comNovaCorrelacao(retencao::executar);
    }
}
