package br.unirio.cloudpath.identity.application;

import br.unirio.cloudpath.identity.application.Limitador.Limite;
import br.unirio.cloudpath.identity.application.Limitador.Reserva;
import java.util.List;
import org.springframework.stereotype.Component;

/** Limita falhas de login por conta e origem, por conta e por origem (RNF01, T14). */
@Component
class LimitadorLogin {

    private final LoginProperties config;
    private final Limitador limitador;

    LimitadorLogin(LoginProperties config) {
        this.config = config;
        this.limitador = new Limitador(config.janela());
    }

    /** Reserva a tentativa antes de conferir a senha, para que chamadas simultâneas não burlem o limite. */
    Tentativa iniciar(String email, String origem) {
        return new Tentativa(limitador.reservar(List.of(
                new Limite(chavePar(email, origem), config.tentativasPorContaEOrigem()),
                new Limite(chaveConta(email), config.tentativasPorConta()),
                new Limite("origem:" + origem, config.tentativasPorOrigem()))));
    }

    /** Após definir a senha pelo link, a pessoa não deve esperar o bloqueio causado pela senha esquecida. */
    void liberar(String email, String origem) {
        limitador.liberar(chavePar(email, origem), chaveConta(email));
    }

    private static String chavePar(String email, String origem) {
        return "par:" + email + "|" + origem;
    }

    private static String chaveConta(String email) {
        return "conta:" + email;
    }

    record Tentativa(Reserva reserva) {

        /** Indica que, se falhar, esta tentativa inicia o bloqueio temporário. */
        boolean ultima() {
            return reserva.ultima();
        }

        /** Só falhas contam para o limite. */
        void sucesso() {
            reserva.baldes().getFirst().reset();
            reserva.baldes().stream().skip(1).forEach(b -> b.addTokens(1));
        }
    }
}
