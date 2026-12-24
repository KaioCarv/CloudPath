package br.unirio.cloudpath.decisionmodel.domain;

import static org.assertj.core.api.Assertions.assertThat;

import br.unirio.cloudpath.decisionmodel.domain.No.Criterio;
import br.unirio.cloudpath.decisionmodel.domain.No.Folha;
import br.unirio.cloudpath.decisionmodel.domain.Problema.Tipo;
import br.unirio.cloudpath.suporte.ArvoreWer;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** T12: regras de publicação do modelo (RF14, RN01). */
@Tag("unitario")
class ValidadorGrafoTest {

    private static final No DC1 = new Criterio("DC1", "D", "P?");
    private static final No DC2 = new Criterio("DC2", "D", "P?");
    private static final No DC3 = new Criterio("DC3", "D", "P?");
    private static final No RETAIN = new Folha(Estrategia.RETAIN);
    private static final No RETIRE = new Folha(Estrategia.RETIRE);

    @Test
    void aceitaOWerEOMenorModeloPossivel() {
        assertThat(ValidadorGrafo.validar(ArvoreWer.TABELA.paraGrafo())).isEmpty();
        assertThat(problemas("DC1", List.of(DC1, RETAIN, RETIRE), sim("DC1", "RETAIN"), nao("DC1", "RETIRE")))
                .isEmpty();
    }

    @Test
    void aceitaVariasEntradasNoMesmoNo() {
        assertThat(problemas("DC1", List.of(DC1, DC2, DC3, RETAIN, RETIRE),
                sim("DC1", "DC2"), nao("DC1", "DC3"), sim("DC2", "DC3"), nao("DC2", "RETAIN"),
                sim("DC3", "RETAIN"), nao("DC3", "RETIRE"))).isEmpty();
    }

    @Test
    void T12_recusaCiclo() {
        assertThat(problemas("DC1", List.of(DC1, DC2, RETAIN),
                sim("DC1", "DC2"), nao("DC1", "RETAIN"), sim("DC2", "DC1"), nao("DC2", "RETAIN")))
                .containsExactly(Tipo.CICLO);
        assertThat(problemas("DC1", List.of(DC1, RETAIN), sim("DC1", "DC1"), nao("DC1", "RETAIN")))
                .containsExactly(Tipo.CICLO);
        // Ciclo isolado do nó inicial.
        assertThat(problemas("DC1", List.of(DC1, DC2, DC3, RETAIN),
                sim("DC1", "RETAIN"), nao("DC1", "RETAIN"), sim("DC2", "DC3"), nao("DC2", "RETAIN"),
                sim("DC3", "DC2"), nao("DC3", "RETAIN")))
                .containsExactly(Tipo.CICLO, Tipo.NO_INALCANCAVEL, Tipo.NO_INALCANCAVEL);
    }

    @Test
    void T12_recusaNoInalcancavel() {
        assertThat(problemas("DC1", List.of(DC1, DC2, RETAIN, RETIRE),
                sim("DC1", "RETAIN"), nao("DC1", "RETAIN"), sim("DC2", "RETAIN"), nao("DC2", "RETAIN")))
                .containsExactly(Tipo.NO_INALCANCAVEL, Tipo.NO_INALCANCAVEL);
    }

    @Test
    void T12_recusaDestinoInvalido() {
        assertThat(problemas("DC1", List.of(DC1, RETAIN), sim("DC1", "RETAIN"), nao("DC1", "DC9")))
                .containsExactly(Tipo.DESTINO_INVALIDO);
        assertThat(problemas("DC1", List.of(DC1, RETAIN), sim("DC1", "RETAIN"), nao("DC1", null)))
                .containsExactly(Tipo.DESTINO_INVALIDO);
    }

    @Test
    void recusaTransicaoAusenteRepetidaOuIndevida() {
        assertThat(problemas("DC1", List.of(DC1, RETAIN), sim("DC1", "RETAIN")))
                .containsExactly(Tipo.TRANSICAO_AUSENTE);
        assertThat(problemas("DC1", List.of(DC1, RETAIN),
                sim("DC1", "RETAIN"), sim("DC1", "RETAIN"), nao("DC1", "RETAIN")))
                .containsExactly(Tipo.TRANSICAO_REPETIDA);
        for (var indevida : List.of(sim("RETAIN", "DC1"), sim("DC9", "RETAIN"),
                new Transicao("DC1", Resposta.DESCONHECIDO, "RETAIN"))) {
            assertThat(problemas("DC1", List.of(DC1, RETAIN),
                    sim("DC1", "RETAIN"), nao("DC1", "RETAIN"), indevida))
                    .as(indevida.toString()).containsExactly(Tipo.TRANSICAO_INVALIDA);
        }
    }

    @Test
    void recusaInicialInvalidoECodigoRepetido() {
        var saidas = new Transicao[] {sim("DC1", "RETAIN"), nao("DC1", "RETAIN")};
        for (String inicial : new String[] {null, "DC9", "RETAIN"}) {
            assertThat(problemas(inicial, List.of(DC1, RETAIN), saidas)).containsExactly(Tipo.INICIAL_INVALIDO);
        }
        assertThat(problemas("DC1", List.of(DC1, DC1, RETAIN), saidas)).containsExactly(Tipo.CODIGO_REPETIDO);
        assertThat(problemas(null, List.of())).containsExactly(Tipo.INICIAL_INVALIDO);
    }

    @Test
    void apontaTodosOsProblemasComMensagemEmPortugues() {
        var grafo = new GrafoDecisao("DC1", List.of(DC1, DC2, RETAIN), List.of(sim("DC1", "DC2"), sim("DC2", "DC1")));
        assertThat(ValidadorGrafo.validar(grafo)).extracting(Problema::mensagem).containsExactly(
                "DC1 não tem destino para Não.", "DC2 não tem destino para Não.",
                "O caminho DC1 → DC2 → DC1 volta ao ponto de partida.",
                "RETAIN não é alcançado a partir de DC1.");
    }

    private static List<Tipo> problemas(String inicial, List<No> nos, Transicao... transicoes) {
        return ValidadorGrafo.validar(new GrafoDecisao(inicial, nos, List.of(transicoes)))
                .stream().map(Problema::tipo).toList();
    }

    private static Transicao sim(String origem, String destino) {
        return new Transicao(origem, Resposta.SIM, destino);
    }

    private static Transicao nao(String origem, String destino) {
        return new Transicao(origem, Resposta.NAO, destino);
    }
}
