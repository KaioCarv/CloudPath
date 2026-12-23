package br.unirio.cloudpath.shared.web;

import java.util.Map;
import org.slf4j.MDC;
import org.springframework.core.task.TaskDecorator;
import org.springframework.stereotype.Component;

/** Leva o identificador de correlação da requisição às tarefas que ela dispara. */
@Component
class CorrelacaoEmSegundoPlano implements TaskDecorator {

    @Override
    public Runnable decorate(Runnable tarefa) {
        Map<String, String> contexto = MDC.getCopyOfContextMap();
        return () -> {
            if (contexto != null) {
                MDC.setContextMap(contexto);
            }
            try {
                tarefa.run();
            } finally {
                MDC.clear();
            }
        };
    }
}
