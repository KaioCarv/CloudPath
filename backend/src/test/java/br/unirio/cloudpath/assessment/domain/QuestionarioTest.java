package br.unirio.cloudpath.assessment.domain;

import static org.assertj.core.api.Assertions.assertThat;

import br.unirio.cloudpath.decisionmodel.domain.MotorDecisao;
import br.unirio.cloudpath.decisionmodel.domain.Resposta;
import br.unirio.cloudpath.decisionmodel.domain.Resultado.Passo;
import br.unirio.cloudpath.suporte.ArvoreWer;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import net.jqwik.api.Example;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.Tag;

/** RF07 e RN03 sem banco. A ordem dos critérios é sempre a do motor. */
@Tag("unitario")
class QuestionarioTest {

    private static final MotorDecisao WER = new MotorDecisao(ArvoreWer.TABELA.paraGrafo());

    record Envio(String criterio, Resposta valor) {}

    @Example
    void RF07_soAceitaOProximoCriterioOuUmDoCaminho() {
        var q = new Questionario(WER, vigentes("DC5", Resposta.SIM));
        assertThat(q.resultado().proximo()).isEqualTo("DC2");
        assertThat(q.aceita("DC5")).isTrue();
        assertThat(q.aceita("DC2")).isTrue();
        assertThat(q.aceita("DC12")).isFalse();
        assertThat(q.aceita("DC7")).isFalse();
    }

    @Example
    void T09_alterarDc5InvalidaDc2() {
        var q = new Questionario(WER, vigentes("DC5", Resposta.SIM, "DC2", Resposta.NAO));
        assertThat(q.invalidadasPor("DC5", Resposta.NAO)).containsExactly("DC2");
        assertThat(q.invalidadasPor("DC5", Resposta.DESCONHECIDO)).containsExactly("DC2");
        assertThat(q.invalidadasPor("DC5", Resposta.SIM)).isEmpty();
        assertThat(q.invalidadasPor("DC2", Resposta.SIM)).isEmpty();
    }

    /** DC6 é alcançado pelos dois lados de DC1; ainda assim precisa ser confirmado outra vez. */
    @Example
    void RN03_criterioComumAosDoisCaminhosTambemEInvalidado() {
        var q = new Questionario(WER, vigentes("DC5", Resposta.NAO, "DC7", Resposta.NAO, "DC8", Resposta.SIM,
                "DC1", Resposta.SIM, "DC3", Resposta.SIM, "DC6", Resposta.SIM));
        assertThat(q.invalidadasPor("DC1", Resposta.NAO)).containsExactlyInAnyOrder("DC3", "DC6");
    }

    @Example
    void RN03_respostaInvalidadaNaoInfluenciaOMotor() {
        var respostas = new ArrayList<>(vigentes("DC5", Resposta.SIM));
        respostas.add(new RespostaRegistrada("DC2", Resposta.NAO, "Texto", null, Instant.EPOCH, true));
        assertThat(new Questionario(WER, respostas).resultado().proximo()).isEqualTo("DC2");
    }

    /**
     * Qualquer sequência de envios aceitos deixa valendo apenas o caminho e, no máximo, um DESCONHECIDO no próximo
     * critério. Nenhuma resposta sobrevive a uma mudança anterior a ela.
     */
    @Property
    void RN03_soOCaminhoPermaneceVigente(@ForAll("sequencias") List<Envio> envios) {
        List<RespostaRegistrada> gravadas = new ArrayList<>();
        for (Envio e : envios) {
            var antes = new Questionario(WER, gravadas);
            if (!antes.aceita(e.criterio())) {
                continue;
            }
            var invalidas = antes.invalidadasPor(e.criterio(), e.valor());
            gravadas.replaceAll(r -> invalidas.contains(r.criterio())
                    ? new RespostaRegistrada(r.criterio(), r.valor(), null, null, Instant.EPOCH, true) : r);
            gravadas.removeIf(r -> r.criterio().equals(e.criterio()));
            gravadas.add(new RespostaRegistrada(e.criterio(), e.valor(), null, null, Instant.EPOCH, false));

            var depois = new Questionario(WER, gravadas).resultado();
            var caminho = depois.caminho().stream().map(Passo::criterio).toList();
            assertThat(gravadas).filteredOn(r -> !r.invalidada()).allSatisfy(r -> assertThat(
                    caminho.contains(r.criterio())
                            || r.criterio().equals(depois.proximo()) && r.valor() == Resposta.DESCONHECIDO).isTrue());
        }
    }

    @Provide
    Arbitrary<List<Envio>> sequencias() {
        var criterios = Arbitraries.of(ArvoreWer.TABELA.criterios().stream().map(c -> c.codigo()).toList());
        return Combinators.combine(criterios, Arbitraries.of(Resposta.class)).as(Envio::new).list().ofMaxSize(80);
    }

    private static List<RespostaRegistrada> vigentes(Object... pares) {
        var respostas = new ArrayList<RespostaRegistrada>();
        for (int i = 0; i < pares.length; i += 2) {
            respostas.add(new RespostaRegistrada(
                    (String) pares[i], (Resposta) pares[i + 1], null, null, Instant.EPOCH, false));
        }
        return respostas;
    }
}
