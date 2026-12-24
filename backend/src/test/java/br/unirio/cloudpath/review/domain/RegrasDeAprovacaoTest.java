package br.unirio.cloudpath.review.domain;

import static br.unirio.cloudpath.review.domain.TipoPreRequisito.ANALISE_RESTRICAO;
import static br.unirio.cloudpath.review.domain.TipoPreRequisito.PLANO_DESATIVACAO;
import static br.unirio.cloudpath.review.domain.TipoPreRequisito.VERIFICACAO_DEPENDENCIAS;
import static org.assertj.core.api.Assertions.assertThat;

import br.unirio.cloudpath.assessment.domain.RestricaoConhecida;
import br.unirio.cloudpath.assessment.domain.RestricaoDeclarada;
import br.unirio.cloudpath.decisionmodel.domain.Estrategia;
import br.unirio.cloudpath.decisionmodel.domain.Resposta;
import br.unirio.cloudpath.decisionmodel.domain.Resultado.Passo;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** RN06 e RN07 (decisão D3), sem banco. */
@Tag("unitario")
class RegrasDeAprovacaoTest {

    private static final RestricaoDeclarada SIM = new RestricaoDeclarada(RestricaoConhecida.SIM, "Contrato");
    private static final RestricaoDeclarada NAO = new RestricaoDeclarada(RestricaoConhecida.NAO, null);
    private static final RestricaoDeclarada NAO_VERIFICADA =
            new RestricaoDeclarada(RestricaoConhecida.NAO_VERIFICADA, null);
    private static final List<Passo> SEM_DC11 = List.of(new Passo("DC5", Resposta.SIM), new Passo("DC2", Resposta.NAO));

    @ParameterizedTest
    @EnumSource(Estrategia.class)
    void RN06_restricaoDeclaradaExigeAnaliseEmQualquerEstrategia(Estrategia e) {
        assertThat(RegrasDeAprovacao.exigidos(e, SIM, SEM_DC11)).contains(ANALISE_RESTRICAO);
        for (var declaracao : new RestricaoDeclarada[] {NAO, NAO_VERIFICADA, null}) {
            assertThat(RegrasDeAprovacao.exigidos(e, declaracao, SEM_DC11)).doesNotContain(ANALISE_RESTRICAO);
        }
    }

    @Test
    void RN06_dc11SimExigeAnaliseMesmoComDeclaracaoNegativa() {
        for (var declaracao : new RestricaoDeclarada[] {NAO, NAO_VERIFICADA, null}) {
            assertThat(RegrasDeAprovacao.exigidos(Estrategia.RETAIN, declaracao,
                    List.of(new Passo("DC9", Resposta.SIM), new Passo("DC11", Resposta.SIM))))
                    .containsExactly(ANALISE_RESTRICAO);
            assertThat(RegrasDeAprovacao.exigidos(Estrategia.REHOST, declaracao, List.of(new Passo("DC11", Resposta.NAO))))
                    .isEmpty();
        }
    }

    @ParameterizedTest
    @EnumSource(Estrategia.class)
    void RN07_soRetireExigePlanoEVerificacao(Estrategia e) {
        var exigidos = RegrasDeAprovacao.exigidos(e, NAO, SEM_DC11);
        if (e == Estrategia.RETIRE) {
            assertThat(exigidos).containsExactly(PLANO_DESATIVACAO, VERIFICACAO_DEPENDENCIAS);
        } else {
            assertThat(exigidos).isEmpty();
        }
    }
}
