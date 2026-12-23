package br.unirio.cloudpath.identity.application;

import br.unirio.cloudpath.shared.web.MuitasTentativasException;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;

/**
 * Limita falhas de login por conta e origem, por conta e por origem (RNF01, T14). O estado fica em
 * memória: vale para uma única instância e é perdido ao reiniciar.
 */
@Component
class LimitadorLogin {

    private final LoginProperties config;
    private final Cache<String, Bucket> baldes;

    LimitadorLogin(LoginProperties config) {
        this.config = config;
        this.baldes = Caffeine.newBuilder().maximumSize(100_000).expireAfterAccess(config.janela()).build();
    }

    /** Reserva a tentativa antes de conferir a senha, para que chamadas simultâneas não burlem o limite. */
    Tentativa iniciar(String email, String origem) {
        var reservados = new ArrayList<Bucket>();
        boolean esgotou = false;
        for (Bucket balde : List.of(
                balde("par:" + email + "|" + origem, config.tentativasPorContaEOrigem()),
                balde("conta:" + email, config.tentativasPorConta()),
                balde("origem:" + origem, config.tentativasPorOrigem()))) {
            ConsumptionProbe sonda = balde.tryConsumeAndReturnRemaining(1);
            if (!sonda.isConsumed()) {
                reservados.forEach(b -> b.addTokens(1));
                throw new MuitasTentativasException(
                        Math.max(1, TimeUnit.NANOSECONDS.toSeconds(sonda.getNanosToWaitForRefill())));
            }
            esgotou |= sonda.getRemainingTokens() == 0;
            reservados.add(balde);
        }
        return new Tentativa(List.copyOf(reservados), esgotou);
    }

    private Bucket balde(String chave, int capacidade) {
        return baldes.get(chave, c -> Bucket.builder()
                .addLimit(l -> l.capacity(capacidade).refillIntervally(capacidade, config.janela()))
                .build());
    }

    /** @param ultima indica que, se falhar, esta tentativa inicia o bloqueio temporário */
    record Tentativa(List<Bucket> baldes, boolean ultima) {

        /** Só falhas contam para o limite. */
        void sucesso() {
            baldes.getFirst().reset();
            baldes.stream().skip(1).forEach(b -> b.addTokens(1));
        }
    }
}
