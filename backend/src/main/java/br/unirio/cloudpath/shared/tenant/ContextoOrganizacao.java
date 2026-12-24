package br.unirio.cloudpath.shared.tenant;

import br.unirio.cloudpath.shared.seguranca.UsuarioAutenticado;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.security.core.context.SecurityContextHolder;

/** Organização vigente: a definida explicitamente ou a do usuário autenticado. */
public final class ContextoOrganizacao {

    private static final ThreadLocal<UUID> EXPLICITA = new ThreadLocal<>();

    private ContextoOrganizacao() {}

    public static Optional<UUID> atual() {
        UUID explicita = EXPLICITA.get();
        if (explicita != null) {
            return Optional.of(explicita);
        }
        var autenticacao = SecurityContextHolder.getContext().getAuthentication();
        return autenticacao != null && autenticacao.getPrincipal() instanceof UsuarioAutenticado usuario
                ? Optional.of(usuario.organizacaoId())
                : Optional.empty();
    }

    public static UUID obrigatoria() {
        return atual().orElseThrow(() -> new IllegalStateException("Sem organização"));
    }

    /** Para operações anteriores à autenticação. A transação deve começar dentro da ação. */
    public static <T> T executarComo(UUID organizacaoId, Supplier<T> acao) {
        UUID anterior = EXPLICITA.get();
        EXPLICITA.set(organizacaoId);
        try {
            return acao.get();
        } finally {
            if (anterior == null) {
                EXPLICITA.remove();
            } else {
                EXPLICITA.set(anterior);
            }
        }
    }
}
