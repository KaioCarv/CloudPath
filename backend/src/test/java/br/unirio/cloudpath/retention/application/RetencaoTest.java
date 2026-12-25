package br.unirio.cloudpath.retention.application;

import static br.unirio.cloudpath.suporte.Banco.atualizar;
import static br.unirio.cloudpath.suporte.Banco.comoApp;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.AdditionalAnswers.delegatesTo;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;

import br.unirio.cloudpath.audit.RegistroAuditoria;
import br.unirio.cloudpath.retention.infrastructure.RetencaoRepository;
import br.unirio.cloudpath.shared.seguranca.Perfil;
import br.unirio.cloudpath.shared.tenant.ContextoOrganizacao;
import br.unirio.cloudpath.suporte.Banco;
import br.unirio.cloudpath.suporte.TesteDeApi;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.transaction.support.TransactionTemplate;

/** D10, D15 e RNF03: prazos, isolamento, agendamento e registro. As garantias por SQL direto ficam em EsquemaTest. */
class RetencaoTest extends TesteDeApi {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final RetencaoProperties PADRAO = config(LocalTime.MIDNIGHT);

    @Autowired
    RetencaoRepository repositorio;

    @Autowired
    RegistroAuditoria auditoria;

    @Autowired
    RetencaoProperties configurada;

    @Autowired
    TransactionTemplate transacao;

    private UUID org;

    @BeforeEach
    void preparar() throws SQLException {
        org = Banco.organizacao();
    }

    @Test
    void D10_prazosPadraoSaoOsDefinidosPelosAutores() {
        assertThat(configurada).isEqualTo(new RetencaoProperties(false, LocalTime.of(3, 0), FUSO, 365, 30, 90, 30));
    }

    @ParameterizedTest
    @ValueSource(strings = {"auditoria-dias=29", "sessao-dias=0", "sistema-excluido-dias=6", "link-senha-dias=0"})
    void D10_prazoAbaixoDoMinimoImpedeAInicializacao(String invalido) {
        var base = new ApplicationContextRunner().withUserConfiguration(ComPrazos.class).withPropertyValues(
                "cloudpath.retencao.horario=03:00", "cloudpath.retencao.fuso=America/Sao_Paulo",
                "cloudpath.retencao.auditoria-dias=30", "cloudpath.retencao.sessao-dias=1",
                "cloudpath.retencao.sistema-excluido-dias=7", "cloudpath.retencao.link-senha-dias=1");
        base.run(c -> assertThat(c).hasNotFailed());
        base.withPropertyValues("cloudpath.retencao." + invalido).run(c -> assertThat(c).hasFailed());
    }

    @EnableConfigurationProperties(RetencaoProperties.class)
    static class ComPrazos {}

    @Test
    void D10_auditoriaEMantidaPor365Dias() throws SQLException {
        for (int dias : List.of(0, 364, 365, 800)) {
            comoApp(org, c -> atualizar(c, "insert into auditoria (id, organizacao_id, acao, ocorrida_em)"
                    + " values (gen_random_uuid(), organizacao_atual(), ?,"
                    + " now() - make_interval(days => ?, hours => 1))",
                    "DIA_" + dias, dias));
        }
        servico(PADRAO, Clock.systemUTC()).executar();
        assertThat(Banco.acoesAuditadas(org)).containsExactlyInAnyOrder("DIA_0", "DIA_364");
        assertThat(execucoes(org)).containsExactly("CONCLUIDA 365/30/90/30 2/0/0/0");
    }

    @Test
    void D10_sessaoSaiTrintaDiasDepoisDeExpirarOuSerRevogada() throws SQLException {
        UUID pessoa = Banco.pessoa(org, Perfil.ANALISTA).id();
        UUID expiradaHa30 = sessao(pessoa, 40, 30, null, null);
        UUID revogadaHa30 = sessao(pessoa, 32, 25, 30, null);
        UUID expiradaHa29 = sessao(pessoa, 36, 29, null, null);
        UUID revogadaHa29 = sessao(pessoa, 30, 23, 29, null);
        // Com a família em vigor, o token já trocado é o que permite detectar reuso.
        UUID trocadaEmVigor = sessao(pessoa, 60, -1, null, 59);
        servico(PADRAO, Clock.systemUTC()).executar();
        assertThat(Banco.consultarComoApp(org, "select id from sessao"))
                .containsExactlyInAnyOrder(expiradaHa29.toString(), revogadaHa29.toString(), trocadaEmVigor.toString())
                .doesNotContain(expiradaHa30.toString(), revogadaHa30.toString());
        assertThat(execucoes(org)).containsExactly("CONCLUIDA 365/30/90/30 0/2/0/0");
    }

    @Test
    void D15_linkDeSenhaSaiTrintaDiasDepoisDeVencer() throws SQLException {
        UUID pessoa = Banco.pessoa(org, Perfil.ANALISTA).id();
        link(pessoa, 30, "usado_em");
        link(pessoa, 30, "invalidado_em");
        // Usado há mais de 30 dias, mas o prazo conta do vencimento.
        UUID vencidoHa29 = link(pessoa, 29, "usado_em");
        link(pessoa, 30, null);
        UUID vigente = link(Banco.pessoa(org, Perfil.ANALISTA).id(), -1, null);
        servico(PADRAO, Clock.systemUTC()).executar();
        assertThat(Banco.consultarComoApp(org, "select id from token_redefinicao"))
                .containsExactlyInAnyOrder(vencidoHa29.toString(), vigente.toString());
        assertThat(execucoes(org)).containsExactly("CONCLUIDA 365/30/90/30 0/0/0/3");
    }

    @Test
    void D10_sistemaExcluidoSemAvaliacaoSaiComSeusItensDepoisDe90Dias() throws SQLException {
        UUID vencido = excluido("Vencido", 90);
        Banco.tecnologia(org, vencido);
        Banco.dependencia(org, vencido, null);
        UUID recente = excluido("Recente", 89);
        UUID ativo = Banco.sistema(org, "Ativo");
        servico(PADRAO, Clock.systemUTC()).executar();
        assertThat(sistemas()).containsExactlyInAnyOrder(recente.toString(), ativo.toString());
        assertThat(Banco.consultarComoApp(org, "select id from tecnologia_sistema union select id from dependencia"))
                .isEmpty();
        assertThat(Banco.consultarComoApp(org,
                "select acao || recurso_id || coalesce(ator_id::text, ' sem ator') from auditoria"))
                .containsExactly("SISTEMA_EXPURGADO" + vencido + " sem ator");
        assertThat(execucoes(org)).containsExactly("CONCLUIDA 365/30/90/30 0/0/1/0");
    }

    @Test
    void D10_sistemaComAvaliacaoFicaArquivadoComOQueReferencia() throws SQLException {
        UUID autor = Banco.pessoa(org, Perfil.ANALISTA).id();
        UUID modelo = Banco.modelo(org, true);
        UUID comRascunho = Banco.sistema(org, "Com rascunho");
        UUID comConcluida = Banco.sistema(org, "Com concluída");
        UUID destino = Banco.sistema(org, "Destino do arquivado");
        UUID destinoDoDestino = Banco.sistema(org, "Destino do destino");
        Banco.dependencia(org, comConcluida, destino);
        Banco.dependencia(org, destino, destinoDoDestino);
        Banco.avaliacao(org, comRascunho, modelo, autor);
        Banco.avaliacaoConcluida(org, comConcluida, modelo, autor);
        for (UUID id : List.of(comRascunho, comConcluida, destino, destinoDoDestino)) {
            excluir(id, 1000);
        }
        servico(PADRAO, Clock.systemUTC()).executar();
        assertThat(sistemas()).hasSize(4);
        assertThat(Banco.consultarComoApp(org, "select id from dependencia")).hasSize(2);
        assertThat(execucoes(org)).containsExactly("CONCLUIDA 365/30/90/30 0/0/0/0");
    }

    @Test
    void D10_cadeiaDeSistemasVencidosSaiDeUmaVez() throws SQLException {
        UUID a = Banco.sistema(org, "A");
        UUID b = Banco.sistema(org, "B");
        UUID c = Banco.sistema(org, "C");
        Banco.dependencia(org, a, b);
        Banco.dependencia(org, b, c);
        for (UUID id : List.of(a, b, c)) {
            excluir(id, 90);
        }
        servico(PADRAO, Clock.systemUTC()).executar();
        assertThat(sistemas()).isEmpty();
        assertThat(Banco.acoesAuditadas(org)).containsOnly("SISTEMA_EXPURGADO").hasSize(3);
    }

    @Test
    void RNF02_falhaDeUmaOrganizacaoEDesfeitaRegistradaENaoAfetaAsOutras() throws SQLException {
        UUID outra = Banco.organizacao();
        for (UUID o : List.of(org, outra)) {
            comoApp(o, c -> atualizar(c, "insert into auditoria (id, organizacao_id, acao, ocorrida_em)"
                    + " values (gen_random_uuid(), organizacao_atual(), 'ANTIGA', now() - interval '400 days')"));
        }
        excluido("Vencido", 90);
        var comFalha = mock(RetencaoRepository.class, delegatesTo(repositorio));
        // A auditoria é a última etapa: o sistema já foi apagado quando a falha ocorre.
        doAnswer(i -> {
            if (ContextoOrganizacao.obrigatoria().equals(org)) {
                throw new IllegalStateException("falha sintética");
            }
            return repositorio.expurgarAuditoria(i.getArgument(0));
        }).when(comFalha).expurgarAuditoria(any());
        var servico = new RetencaoService(comFalha, auditoria, PADRAO, transacao, Clock.systemUTC());
        servico.executar();
        servico.executar();
        assertThat(sistemas()).hasSize(1);
        assertThat(Banco.acoesAuditadas(org)).containsExactly("ANTIGA");
        assertThat(execucoes(org)).containsExactly("FALHA 365/30/90/30 -");
        assertThat(Banco.acoesAuditadas(outra)).isEmpty();
        assertThat(execucoes(outra)).containsExactly("CONCLUIDA 365/30/90/30 1/0/0/0");

        // Corrigida a causa, a verificação seguinte do mesmo dia conclui a limpeza.
        servico(PADRAO, Clock.systemUTC()).executar();
        assertThat(sistemas()).isEmpty();
        assertThat(execucoes(org)).containsExactlyInAnyOrder("FALHA 365/30/90/30 -", "CONCLUIDA 365/30/90/30 1/0/1/0");
    }

    @Test
    void D10_limpaUmaVezPorDiaAPartirDoHorarioNoFusoConfigurado() throws SQLException {
        var asTres = config(LocalTime.of(3, 0));
        // 05:59 em UTC são 02:59 em São Paulo.
        LocalDate hoje = LocalDate.now(ZoneOffset.UTC);
        servico(asTres, em(hoje, "05:59")).executar();
        assertThat(execucoes(org)).isEmpty();
        servico(asTres, em(hoje, "06:00")).executar();
        excluido("Vencido depois da limpeza do dia", 90);
        servico(asTres, em(hoje, "23:00")).executar();
        // 01:00 em UTC do dia seguinte ainda é a mesma data em São Paulo.
        servico(asTres, em(hoje.plusDays(1), "01:00")).executar();
        assertThat(execucoes(org)).hasSize(1);
        assertThat(sistemas()).hasSize(1);
        servico(asTres, em(hoje.plusDays(1), "06:00")).executar();
        assertThat(sistemas()).isEmpty();
        assertThat(Banco.consultarComoApp(org, "select dia from execucao_retencao order by dia"))
                .containsExactly(hoje.toString(), hoje.plusDays(1).toString());
    }

    @Test
    void D10_outraInstanciaLimpandoAMesmaOrganizacaoNaoEAguardadaNemRepetida() throws SQLException {
        comoApp(org, c -> {
            assertThat(Banco.textos(c,
                    "select pg_try_advisory_xact_lock(hashtextextended('retencao:' || organizacao_atual(), 0))"))
                    .containsExactly("t");
            servico(PADRAO, Clock.systemUTC()).executar();
            return null;
        });
        assertThat(execucoes(org)).isEmpty();
        servico(PADRAO, Clock.systemUTC()).executar();
        assertThat(execucoes(org)).hasSize(1);
    }

    private RetencaoService servico(RetencaoProperties config, Clock relogio) {
        return new RetencaoService(repositorio, auditoria, config, transacao, relogio);
    }

    private static RetencaoProperties config(LocalTime horario) {
        return new RetencaoProperties(true, horario, FUSO, 365, 30, 90, 30);
    }

    private static Clock em(LocalDate dia, String hora) {
        return Clock.fixed(Instant.parse(dia + "T" + hora + ":00Z"), ZoneOffset.UTC);
    }

    private UUID excluido(String nome, int dias) throws SQLException {
        UUID id = Banco.sistema(org, nome);
        excluir(id, dias);
        return id;
    }

    private void excluir(UUID sistema, int dias) throws SQLException {
        comoApp(org, c -> atualizar(c,
                "update sistema set excluido_em = now() - make_interval(days => ?, hours => 1) where id = ?",
                dias, sistema));
    }

    /** Prazos em dias e uma hora atrás, para provar o limite exato; família que expira em -1 ainda está em vigor. */
    private UUID sessao(UUID pessoa, int criada, int familiaExpira, Integer revogada, Integer usada)
            throws SQLException {
        UUID id = UUID.randomUUID();
        comoApp(org, c -> atualizar(c, """
                insert into sessao (id, organizacao_id, usuario_id, familia_id, tipo, token_hash, criada_em, expira_em,
                                    familia_expira_em)
                values (?, organizacao_atual(), ?, gen_random_uuid(), 'RENOVACAO', sha256(?::text::bytea),
                        now() - make_interval(days => ?), now() - make_interval(days => ?) + interval '1 hour',
                        now() - make_interval(days => ?, hours => 1))
                """, id, pessoa, id.toString(), criada, criada, familiaExpira));
        comoApp(org, c -> atualizar(c, """
                update sessao set revogada_em = now() - make_interval(days => ?, hours => 1),
                                  usada_em = now() - make_interval(days => ?)
                 where id = ?
                """, revogada, usada, id));
        return id;
    }

    /** Vencido há tantos dias e uma hora, para provar o limite exato. A coluna indica como foi encerrado, um dia antes. */
    private UUID link(UUID pessoa, int vencido, String encerradoEm) throws SQLException {
        UUID id = UUID.randomUUID();
        return comoApp(org, c -> {
            atualizar(c, """
                    insert into token_redefinicao
                        (id, organizacao_id, usuario_id, finalidade, token_hash, criado_em, expira_em)
                    values (?, organizacao_atual(), ?, 'CONVITE', sha256(?::text::bytea),
                            now() - make_interval(days => ? + 3), now() - make_interval(days => ?, hours => 1))
                    """, id, pessoa, id.toString(), vencido, vencido);
            if (encerradoEm != null) {
                atualizar(c, "update token_redefinicao set " + encerradoEm + " = expira_em - interval '1 day' where id = ?", id);
            }
            return id;
        });
    }

    private List<String> sistemas() throws SQLException {
        return Banco.consultarComoApp(org, "select id from sistema");
    }

    private static List<String> execucoes(UUID organizacao) throws SQLException {
        return Banco.consultarComoApp(organizacao, """
                select situacao || ' ' || auditoria_dias || '/' || sessao_dias || '/' || sistema_dias || '/' || link_senha_dias || ' '
                       || coalesce(auditorias_removidas || '/' || sessoes_removidas || '/' || sistemas_removidos
                                   || '/' || links_senha_removidos, '-')
                  from execucao_retencao
                """);
    }
}
