package br.unirio.cloudpath.shared.web;

import br.unirio.cloudpath.shared.web.Problemas.CampoInvalido;
import java.util.List;
import org.apache.tomcat.util.http.InvalidParameterException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
class TratadorErros extends ResponseEntityExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(TratadorErros.class);

    @ExceptionHandler(ApiException.class)
    ResponseEntity<Object> prevista(ApiException e) {
        var cabecalhos = new HttpHeaders();
        if (e instanceof MuitasTentativasException excesso) {
            cabecalhos.set(HttpHeaders.RETRY_AFTER, Long.toString(excesso.segundosDeEspera()));
        }
        List<CampoInvalido> campos = e instanceof DadosInvalidosException d ? List.of(d.campo()) : List.of();
        var problema = Problemas.criar(e.codigo(), campos);
        e.detalhes().forEach(problema::setProperty);
        return ResponseEntity.status(e.codigo().status()).headers(cabecalhos).body(problema);
    }

    /** Duas gravações simultâneas do mesmo registro (@Version). */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    ResponseEntity<Object> concorrente(OptimisticLockingFailureException e) {
        return resposta(CodigoErro.CONFLITO_DE_VERSAO, List.of(), new HttpHeaders(), CodigoErro.CONFLITO_DE_VERSAO.status());
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<Object> negada(AccessDeniedException e) {
        return resposta(CodigoErro.ACESSO_NEGADO, List.of(), new HttpHeaders(), CodigoErro.ACESSO_NEGADO.status());
    }

    /** Consulta malformada, como "?=". O Tomcat só a recusa quando o parâmetro é lido, já dentro do controller. */
    @ExceptionHandler(InvalidParameterException.class)
    ResponseEntity<Object> parametroMalformado(InvalidParameterException e) {
        var codigo = CodigoErro.REQUISICAO_INVALIDA;
        return resposta(codigo, List.of(), new HttpHeaders(), codigo.status());
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Object> inesperada(Exception e) {
        LOG.error("Falha não prevista", e);
        return resposta(CodigoErro.ERRO_INTERNO, List.of(), new HttpHeaders(), CodigoErro.ERRO_INTERNO.status());
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException e, HttpHeaders cabecalhos, HttpStatusCode status, WebRequest req) {
        var campos = e.getBindingResult().getFieldErrors().stream()
                .map(f -> new CampoInvalido(f.getField(), f.getDefaultMessage()))
                .toList();
        return resposta(CodigoErro.DADOS_INVALIDOS, campos, cabecalhos, status);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException e, HttpHeaders cabecalhos, HttpStatusCode status, WebRequest req) {
        var campos = e.getParameterValidationResults().stream()
                .flatMap(r -> r.getResolvableErrors().stream()
                        .map(erro -> new CampoInvalido(
                                r.getMethodParameter().getParameterName(), erro.getDefaultMessage())))
                .toList();
        return resposta(CodigoErro.DADOS_INVALIDOS, campos, cabecalhos, status);
    }

    /** Demais exceções do Spring MVC: mantém o status e omite detalhes internos. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception e, Object corpo, HttpHeaders cabecalhos, HttpStatusCode status, WebRequest req) {
        CodigoErro codigo = status.value() == 404
                ? CodigoErro.NAO_ENCONTRADO
                : status.is4xxClientError() ? CodigoErro.REQUISICAO_INVALIDA : CodigoErro.ERRO_INTERNO;
        return resposta(codigo, List.of(), cabecalhos, status);
    }

    private static ResponseEntity<Object> resposta(
            CodigoErro codigo, List<CampoInvalido> campos, HttpHeaders cabecalhos, HttpStatusCode status) {
        var problema = Problemas.criar(codigo, campos);
        problema.setStatus(status.value());
        return ResponseEntity.status(status).headers(cabecalhos).body(problema);
    }
}
