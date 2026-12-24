package br.unirio.cloudpath.shared.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Gera o identificador que liga resposta, log e auditoria. Valor enviado pelo cliente é ignorado. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelacaoFilter extends OncePerRequestFilter {

    private static final String CHAVE = "correlacaoId";

    public static String atual() {
        return MDC.get(CHAVE);
    }

    /** Para tarefa que não nasce de uma requisição, como a limpeza agendada. */
    public static void comNovaCorrelacao(Runnable tarefa) {
        MDC.put(CHAVE, UUID.randomUUID().toString());
        try {
            tarefa.run();
        } finally {
            MDC.remove(CHAVE);
        }
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse resp, FilterChain cadeia)
            throws ServletException, IOException {
        String id = UUID.randomUUID().toString();
        MDC.put(CHAVE, id);
        resp.setHeader("X-Correlacao-Id", id);
        try {
            cadeia.doFilter(req, resp);
        } finally {
            MDC.remove(CHAVE);
        }
    }
}
