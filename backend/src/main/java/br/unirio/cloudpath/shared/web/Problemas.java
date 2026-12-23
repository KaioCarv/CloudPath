package br.unirio.cloudpath.shared.web;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Monta respostas RFC 9457 iguais para controllers e filtros. */
@Component
public class Problemas {

    public record CampoInvalido(String campo, String mensagem) {}

    private final JsonMapper json;

    Problemas(JsonMapper json) {
        this.json = json;
    }

    static ProblemDetail criar(CodigoErro codigo, List<CampoInvalido> campos) {
        var problema = ProblemDetail.forStatus(codigo.status());
        problema.setTitle(codigo.mensagem());
        problema.setProperty("codigo", codigo.name());
        problema.setProperty("correlacaoId", CorrelacaoFilter.atual());
        if (!campos.isEmpty()) {
            problema.setProperty("camposInvalidos", campos);
        }
        return problema;
    }

    public void escrever(HttpServletResponse resposta, CodigoErro codigo) throws IOException {
        resposta.setStatus(codigo.status().value());
        resposta.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        resposta.setCharacterEncoding(StandardCharsets.UTF_8.name());
        resposta.getWriter().write(json.writeValueAsString(criar(codigo, List.of())));
    }
}
