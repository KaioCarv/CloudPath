package br.unirio.cloudpath.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.unirio.cloudpath.shared.web.MuitasTentativasException;
import java.time.Duration;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("unitario")
class LimitadorLoginTest {

    private final LimitadorLogin limitador =
            new LimitadorLogin(new LoginProperties(Duration.ofMinutes(15), 3, 5, 6));

    @Test
    void bloqueiaAposOLimiteDeFalhasEInformaEspera() {
        assertThat(limitador.iniciar("a", "1").ultima()).isFalse();
        assertThat(limitador.iniciar("a", "1").ultima()).isFalse();
        assertThat(limitador.iniciar("a", "1").ultima()).isTrue();
        assertThatThrownBy(() -> limitador.iniciar("a", "1"))
                .isInstanceOfSatisfying(MuitasTentativasException.class,
                        e -> assertThat(e.segundosDeEspera()).isBetween(1L, 900L));
    }

    @Test
    void sucessoNaoContaComoFalha() {
        for (int i = 0; i < 20; i++) {
            limitador.iniciar("a", "1").sucesso();
        }
        assertThat(limitador.iniciar("a", "1").ultima()).isFalse();
    }

    @Test
    void limitaContaAtacadaDeVariasOrigens() {
        for (int i = 0; i < 5; i++) {
            limitador.iniciar("a", "origem" + i);
        }
        assertThatThrownBy(() -> limitador.iniciar("a", "nova")).isInstanceOf(MuitasTentativasException.class);
    }

    @Test
    void limitaOrigemQueTestaVariasContas() {
        for (int i = 0; i < 6; i++) {
            limitador.iniciar("conta" + i, "1");
        }
        assertThatThrownBy(() -> limitador.iniciar("outra", "1")).isInstanceOf(MuitasTentativasException.class);
        assertThat(limitador.iniciar("outra", "2").ultima()).isFalse();
    }
}
