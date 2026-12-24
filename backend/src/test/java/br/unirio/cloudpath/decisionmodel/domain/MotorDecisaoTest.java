package br.unirio.cloudpath.decisionmodel.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.unirio.cloudpath.decisionmodel.domain.Resultado.Passo;
import br.unirio.cloudpath.decisionmodel.domain.Resultado.Status;
import br.unirio.cloudpath.suporte.ArvoreWer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.FieldSource;

/** RF09, RN02 e RN08 sobre WER-2025-v1. A mesma tabela é comparada com o banco em ModeloTest. */
@Tag("unitario")
class MotorDecisaoTest {

    static final List<String> CAMINHOS = ArvoreWer.CAMINHOS;

    private final GrafoDecisao grafo = ArvoreWer.TABELA.paraGrafo();
    private final MotorDecisao motor = new MotorDecisao(grafo);

    @ParameterizedTest
    @FieldSource("CAMINHOS")
    void T01_a_T07_e_todos_os_caminhos(String caminho) {
        var respostas = ArvoreWer.respostas(caminho);
        var r = motor.executar(respostas);
        assertThat(r.status()).isEqualTo(Status.CONCLUIDA);
        assertThat(r.estrategia()).hasToString(ArvoreWer.estrategia(caminho));
        assertThat(r.caminho()).isEqualTo(passos(respostas));
        assertThat(r.proximo()).isNull();
    }

    @Test
    void osCaminhosEsperadosSaoTodosOsDoGrafoEUsamAs24Arestas() {
        assertThat(grafo.nos()).hasSize(12 + 7);
        assertThat(grafo.transicoes()).hasSize(24);
        var esperados = CAMINHOS.stream().map(c -> passos(ArvoreWer.respostas(c)) + ArvoreWer.estrategia(c)).toList();
        var existentes = new ArrayList<String>();
        enumerar(Map.of(), existentes);
        assertThat(existentes).hasSize(16).containsExactlyInAnyOrderElementsOf(esperados);

        var arestas = new HashSet<Passo>();
        CAMINHOS.forEach(c -> arestas.addAll(passos(ArvoreWer.respostas(c))));
        assertThat(arestas).hasSize(24);
    }

    @Test
    void T08_respostaDesconhecidaOuAusenteDeixaPendente() {
        for (Map<String, Resposta> respostas : List.of(
                Map.<String, Resposta>of(), Map.of("DC5", Resposta.DESCONHECIDO),
                Map.of("DC5", Resposta.DESCONHECIDO, "DC2", Resposta.NAO, "DC12", Resposta.NAO))) {
            assertThat(motor.executar(respostas)).isEqualTo(new Resultado(null, List.of(), "DC5"));
        }
        // Exemplo da seção 7 do PDF: para em DC12, sem estratégia.
        var r = motor.executar(Map.of("DC5", Resposta.SIM, "DC2", Resposta.NAO, "DC12", Resposta.DESCONHECIDO));
        assertThat(r.status()).isEqualTo(Status.PENDENTE);
        assertThat(r).isEqualTo(new Resultado(
                null, List.of(new Passo("DC5", Resposta.SIM), new Passo("DC2", Resposta.NAO)), "DC12"));
    }

    @ParameterizedTest
    @FieldSource("CAMINHOS")
    void RN02_desconhecidoEmQualquerPontoDoCaminhoBloqueia(String caminho) {
        for (String criterio : ArvoreWer.respostas(caminho).keySet()) {
            var respostas = ArvoreWer.respostas(caminho);
            respostas.put(criterio, Resposta.DESCONHECIDO);
            var r = motor.executar(respostas);
            assertThat(r.estrategia()).isNull();
            assertThat(r.proximo()).isEqualTo(criterio);
        }
    }

    @Test
    void RN01_modeloInvalidoNaoExecuta() {
        assertThatThrownBy(() -> new MotorDecisao(new GrafoDecisao("DC1", List.of(), List.of())))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void tabelaEGrafoSaoEquivalentes() {
        assertThat(TabelaDecisao.de(grafo)).isEqualTo(ArvoreWer.TABELA);
    }

    private void enumerar(Map<String, Resposta> respostas, List<String> completos) {
        var r = motor.executar(respostas);
        if (r.status() == Status.CONCLUIDA) {
            completos.add(r.caminho().toString() + r.estrategia());
            return;
        }
        for (Resposta resposta : List.of(Resposta.SIM, Resposta.NAO)) {
            var proximas = new HashMap<>(respostas);
            proximas.put(r.proximo(), resposta);
            enumerar(proximas, completos);
        }
    }

    private static List<Passo> passos(Map<String, Resposta> respostas) {
        return respostas.entrySet().stream().map(e -> new Passo(e.getKey(), e.getValue())).toList();
    }
}
