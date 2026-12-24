package br.unirio.cloudpath.inventory.infrastructure;

import br.unirio.cloudpath.inventory.domain.Ambiente;
import br.unirio.cloudpath.inventory.domain.Criticidade;
import br.unirio.cloudpath.shared.tenant.ContextoOrganizacao;
import java.util.UUID;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Sistemas sintéticos, só no perfil dev, para as organizações criadas pela semente de identidade.
 * Sistema que já existe não é tocado, mesmo que tenha sido alterado ou excluído pela interface.
 */
@Component
@Profile("dev")
@Order(2)
class SementeInventario implements ApplicationRunner {

    private static final String AURORA = "00000001";
    private static final String BOREAL = "00000002";
    private static final String AVISO = "Dado sintético de demonstração.";

    private final JdbcClient jdbc;
    private final TransactionTemplate transacao;

    SementeInventario(JdbcClient jdbc, TransactionTemplate transacao) {
        this.jdbc = jdbc;
        this.transacao = transacao;
    }

    @Override
    public void run(ApplicationArguments args) {
        semear(AURORA, () -> {
            UUID cadastro = id(AURORA, 101);
            if (sistema(cadastro, "Cadastro de Pessoas (fictício)", "Cliente-servidor em duas camadas",
                    Ambiente.PRODUCAO, Criticidade.CRITICA)) {
                tecnologia(cadastro, "Linguagem", "Delphi", "7");
                tecnologia(cadastro, "Banco de dados", "Oracle Database", "11g");
            }
            UUID portal = id(AURORA, 102);
            if (sistema(portal, "Portal de Matrículas (fictício)", "Aplicação web em camadas",
                    Ambiente.PRODUCAO, Criticidade.ALTA)) {
                tecnologia(portal, "Linguagem", "Java", "8");
                tecnologia(portal, "Servidor de aplicação", "WildFly", "10");
                dependencia(portal, cadastro, null, "Banco de dados", Criticidade.CRITICA);
                dependencia(portal, null, "Serviço de pagamentos (fictício)", "API", Criticidade.MEDIA);
            }
            sistema(id(AURORA, 103), "Acervo Digital (fictício)", null,
                    Ambiente.HOMOLOGACAO, Criticidade.BAIXA);
        });
        semear(BOREAL, () -> sistema(id(BOREAL, 101), "Controle de Estoque (fictício)", null,
                Ambiente.PRODUCAO, Criticidade.MEDIA));
    }

    private void semear(String prefixo, Runnable acao) {
        ContextoOrganizacao.executarComo(id(prefixo, 0), () -> {
            transacao.executeWithoutResult(s -> acao.run());
            return null;
        });
    }

    /** Verdadeiro se o sistema foi criado agora. Sem a organização, não faz nada. */
    private boolean sistema(UUID id, String nome, String arquitetura, Ambiente ambiente, Criticidade criticidade) {
        return jdbc.sql("""
                insert into sistema (id, organizacao_id, nome, descricao, arquitetura, ambiente, criticidade,
                                     criado_em, atualizado_em)
                select ?, id, ?, ?, ?, ?, ?, now(), now() from organizacao
                on conflict do nothing
                """)
                .params(id, nome, AVISO, arquitetura, ambiente.name(), criticidade.name())
                .update() == 1;
    }

    private void tecnologia(UUID sistema, String tipo, String nome, String versao) {
        jdbc.sql("""
                insert into tecnologia_sistema (id, organizacao_id, sistema_id, tipo, nome, versao_tecnologia,
                                                criado_em, atualizado_em)
                values (?, organizacao_atual(), ?, ?, ?, ?, now(), now())
                """)
                .params(UUID.randomUUID(), sistema, tipo, nome, versao)
                .update();
    }

    private void dependencia(
            UUID origem, UUID destino, String nomeExterno, String tipo, Criticidade criticidade) {
        jdbc.sql("""
                insert into dependencia (id, organizacao_id, origem_id, destino_id, nome_externo, tipo, criticidade,
                                         descricao, criado_em, atualizado_em)
                values (?, organizacao_atual(), ?, ?, ?, ?, ?, ?, now(), now())
                """)
                .params(UUID.randomUUID(), origem, destino, nomeExterno, tipo, criticidade.name(), AVISO)
                .update();
    }

    private static UUID id(String prefixo, int sequencia) {
        return UUID.fromString("%s-0000-4000-8000-%012d".formatted(prefixo, sequencia));
    }
}
