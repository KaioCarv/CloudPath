package br.unirio.cloudpath.assessment.domain;

import br.unirio.cloudpath.decisionmodel.domain.Estrategia;
import br.unirio.cloudpath.decisionmodel.domain.Resposta;
import br.unirio.cloudpath.decisionmodel.domain.Resultado;
import br.unirio.cloudpath.decisionmodel.domain.Resultado.Passo;
import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

/** Resultado do modelo registrado na conclusão (RF10). Não é a decisão do gestor, que fica na revisão. */
public record Recomendacao(Estrategia estrategia, List<Passo> caminho, String justificativa, Instant criadaEm) {

    public Recomendacao {
        caminho = List.copyOf(caminho);
    }

    /** O texto apenas descreve o caminho percorrido; nada é inferido. */
    public static Recomendacao de(Resultado resultado, String modelo, Instant agora) {
        String respostas = resultado.caminho().stream()
                .map(p -> p.criterio() + " = " + (p.resposta() == Resposta.SIM ? "Sim" : "Não"))
                .collect(Collectors.joining(", "));
        String nome = resultado.estrategia().name();
        return new Recomendacao(resultado.estrategia(), resultado.caminho(),
                "No modelo " + modelo + ", as respostas " + respostas + " levam a "
                        + nome.charAt(0) + nome.substring(1).toLowerCase(java.util.Locale.ROOT) + ".",
                agora);
    }

    public Resultado resultado() {
        return new Resultado(estrategia, caminho, null);
    }
}
