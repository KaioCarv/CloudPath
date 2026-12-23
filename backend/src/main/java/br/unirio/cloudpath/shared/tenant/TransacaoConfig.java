package br.unirio.cloudpath.shared.tenant;

import jakarta.persistence.EntityManagerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration(proxyBeanMethods = false)
class TransacaoConfig {

    @Bean
    PlatformTransactionManager transactionManager(EntityManagerFactory fabrica) {
        return new TransacaoComOrganizacao(fabrica);
    }
}
