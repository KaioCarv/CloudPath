package br.unirio.cloudpath.identity.application;

import br.unirio.cloudpath.shared.web.MuitasTentativasException;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Conta usos por chave em uma janela. O estado fica em memória: vale para uma única instância e é
 * perdido ao reiniciar.
 */
final class Limitador {

    record Limite(String chave, int capacidade) {}

    /** @param ultima indica que ao menos um dos limites se esgotou com este uso */
    record Reserva(List<Bucket> baldes, boolean ultima) {}

    private final Duration janela;
    private final Cache<String, Bucket> baldes;

    Limitador(Duration janela) {
        this.janela = janela;
        this.baldes = Caffeine.newBuilder().maximumSize(100_000).expireAfterAccess(janela).build();
    }

    /** Consome um uso de cada limite ou, se algum estiver esgotado, nenhum. */
    Reserva reservar(List<Limite> limites) {
        var reservados = new ArrayList<Bucket>();
        boolean esgotou = false;
        for (Limite limite : limites) {
            Bucket balde = balde(limite);
            ConsumptionProbe sonda = balde.tryConsumeAndReturnRemaining(1);
            if (!sonda.isConsumed()) {
                reservados.forEach(b -> b.addTokens(1));
                throw new MuitasTentativasException(
                        Math.max(1, TimeUnit.NANOSECONDS.toSeconds(sonda.getNanosToWaitForRefill())));
            }
            esgotou |= sonda.getRemainingTokens() == 0;
            reservados.add(balde);
        }
        return new Reserva(List.copyOf(reservados), esgotou);
    }

    void liberar(String... chaves) {
        baldes.invalidateAll(List.of(chaves));
    }

    private Bucket balde(Limite limite) {
        return baldes.get(limite.chave(), c -> Bucket.builder()
                .addLimit(l -> l.capacity(limite.capacidade()).refillIntervally(limite.capacidade(), janela))
                .build());
    }
}
