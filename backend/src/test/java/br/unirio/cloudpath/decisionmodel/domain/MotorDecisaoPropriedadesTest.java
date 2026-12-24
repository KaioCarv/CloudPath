package br.unirio.cloudpath.decisionmodel.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.unirio.cloudpath.decisionmodel.domain.Resultado.Passo;
import br.unirio.cloudpath.decisionmodel.domain.TabelaDecisao.LinhaCriterio;
import br.unirio.cloudpath.suporte.ArvoreWer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import net.jqwik.api.EdgeCases;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.Tag;
import net.jqwik.api.Tuple;
import net.jqwik.api.statistics.Statistics;

/** Propriedades do motor (RNF05, RN02, RN03). Respostas ausentes também são geradas. */
@Tag("unitario")
class MotorDecisaoPropriedadesTest {

    private static final GrafoDecisao GRAFO = ArvoreWer.TABELA.paraGrafo();
    private static final MotorDecisao MOTOR = new MotorDecisao(GRAFO);

    @Property
    void RNF05_mesmasRespostasGeramOMesmoResultado(
            @ForAll("respostas") Map<String, Resposta> respostas, @ForAll Random sorteio) {
        // A ordem em que o banco devolve nós e transições não importa.
        var nos = new ArrayList<>(GRAFO.nos());
        var transicoes = new ArrayList<>(GRAFO.transicoes());
        Collections.shuffle(nos, sorteio);
        Collections.shuffle(transicoes, sorteio);
        var outro = new MotorDecisao(new GrafoDecisao(GRAFO.inicial(), nos, transicoes));
        assertThat(MOTOR.executar(respostas)).isEqualTo(MOTOR.executar(respostas)).isEqualTo(outro.executar(respostas));
    }

    @Property
    void RN03_respostasForaDoCaminhoNaoInfluenciam(
            @ForAll("respostas") Map<String, Resposta> respostas, @ForAll("respostas") Map<String, Resposta> outras) {
        var esperado = MOTOR.executar(respostas);
        var alteradas = new HashMap<>(outras);
        alteradas.remove(esperado.proximo());
        esperado.caminho().forEach(p -> alteradas.put(p.criterio(), p.resposta()));
        assertThat(MOTOR.executar(alteradas)).isEqualTo(esperado);
    }

    @Property
    void RN02_soConcluiQuandoTodoOCaminhoFoiRespondido(@ForAll("respostas") Map<String, Resposta> respostas) {
        var r = MOTOR.executar(respostas);
        assertThat(r.caminho()).allSatisfy(p -> {
            assertThat(p.resposta()).isNotEqualTo(Resposta.DESCONHECIDO);
            assertThat(respostas).containsEntry(p.criterio(), p.resposta());
        });
        assertThat(r.caminho().stream().map(Passo::criterio)).doesNotHaveDuplicates();
        if (r.estrategia() == null) {
            assertThat(respostas.getOrDefault(r.proximo(), Resposta.DESCONHECIDO)).isEqualTo(Resposta.DESCONHECIDO);
        } else {
            assertThat(r.proximo()).isNull();
        }
        Statistics.label("concluída").collect(r.estrategia() != null)
                .coverage(c -> {
                    c.check(true).percentage(p -> p > 5);
                    c.check(false).percentage(p -> p > 5);
                });
    }

    /** Para qualquer tabela: ou o validador a recusa, ou toda execução termina. */
    @Property
    void T12_tabelaAceitaSempreTermina(@ForAll("tabelas") TabelaDecisao tabela, @ForAll boolean sim) {
        var grafo = tabela.paraGrafo();
        boolean valida = ValidadorGrafo.validar(grafo).isEmpty();
        Statistics.label("válida").collect(valida).coverage(c -> {
            c.check(true).percentage(p -> p > 5);
            c.check(false).percentage(p -> p > 5);
        });
        if (!valida) {
            assertThatThrownBy(() -> new MotorDecisao(grafo)).isInstanceOf(IllegalArgumentException.class);
            return;
        }
        var respostas = new HashMap<String, Resposta>();
        tabela.criterios().forEach(c -> respostas.put(c.codigo(), sim ? Resposta.SIM : Resposta.NAO));
        var r = new MotorDecisao(grafo).executar(respostas);
        assertThat(r.estrategia()).isNotNull();
        assertThat(r.caminho()).hasSizeBetween(1, tabela.criterios().size());
    }

    @Provide
    Arbitrary<Map<String, Resposta>> respostas() {
        // Peso maior para SIM e NAO, para que parte das execuções chegue ao fim.
        var resposta = Arbitraries.frequency(
                Tuple.of(6, Resposta.SIM), Tuple.of(6, Resposta.NAO),
                Tuple.of(1, Resposta.DESCONHECIDO));
        var codigos = ArvoreWer.TABELA.criterios().stream().map(LinhaCriterio::codigo).toList();
        return Arbitraries.maps(Arbitraries.of(codigos), resposta).ofMinSize(0).ofMaxSize(codigos.size())
                .edgeCases(EdgeCases.Config::none);
    }

    @Provide
    Arbitrary<TabelaDecisao> tabelas() {
        return Arbitraries.integers().between(1, 4).flatMap(n -> {
            var destinos = Stream.concat(IntStream.rangeClosed(1, n).mapToObj(i -> "DC" + i),
                    Stream.of("REHOST", "RETAIN", "RETIRE")).toList();
            var destino = Arbitraries.of(destinos).injectNull(0.03);
            return Combinators.combine(destino.list().ofSize(n), destino.list().ofSize(n)).as((sim, nao) ->
                    new TabelaDecisao("DC1", IntStream.range(0, n)
                            .mapToObj(i -> new LinhaCriterio("DC" + (i + 1), "D", "P?", sim.get(i), nao.get(i)))
                            .toList()));
        });
    }
}
