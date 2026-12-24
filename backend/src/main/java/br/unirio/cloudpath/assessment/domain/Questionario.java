package br.unirio.cloudpath.assessment.domain;

import br.unirio.cloudpath.decisionmodel.domain.MotorDecisao;
import br.unirio.cloudpath.decisionmodel.domain.Resposta;
import br.unirio.cloudpath.decisionmodel.domain.Resultado;
import br.unirio.cloudpath.decisionmodel.domain.Resultado.Passo;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Regras do questionário adaptativo (RF07, RN03) sobre as respostas gravadas. A ordem vem sempre do motor. */
public final class Questionario {

    private final Map<String, Resposta> vigentes;
    private final Resultado resultado;

    public Questionario(MotorDecisao motor, Collection<RespostaRegistrada> respostas) {
        this.vigentes = respostas.stream().filter(r -> !r.invalidada())
                .collect(Collectors.toUnmodifiableMap(RespostaRegistrada::criterio, RespostaRegistrada::valor));
        this.resultado = motor.executar(vigentes);
    }

    public Resultado resultado() {
        return resultado;
    }

    /** Só se responde o próximo critério ou um que já esteja no caminho. */
    public boolean aceita(String criterio) {
        return criterio.equals(resultado.proximo()) || percorridos().contains(criterio);
    }

    /**
     * Respostas que deixam de valer se o critério receber o novo valor: todas as posteriores a ele, ainda que o
     * novo caminho volte a passar por elas. Repetir o valor não invalida nada.
     */
    public Set<String> invalidadasPor(String criterio, Resposta novo) {
        if (vigentes.get(criterio) == novo) {
            return Set.of();
        }
        var posteriores = new LinkedHashSet<>(vigentes.keySet());
        for (String anterior : percorridos()) {
            if (anterior.equals(criterio)) {
                break;
            }
            posteriores.remove(anterior);
        }
        posteriores.remove(criterio);
        return posteriores;
    }

    private Collection<String> percorridos() {
        return resultado.caminho().stream().map(Passo::criterio).toList();
    }
}
