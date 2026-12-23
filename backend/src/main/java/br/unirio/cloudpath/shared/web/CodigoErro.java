package br.unirio.cloudpath.shared.web;

import org.springframework.http.HttpStatus;

/** Códigos estáveis de erro da API. A descrição está em docs/api/ERROS.md. */
public enum CodigoErro {
    DADOS_INVALIDOS(HttpStatus.BAD_REQUEST, "Dados inválidos"),
    CREDENCIAIS_INVALIDAS(HttpStatus.UNAUTHORIZED, "E-mail ou senha inválidos"),
    NAO_AUTENTICADO(HttpStatus.UNAUTHORIZED, "Sessão ausente ou expirada"),
    ACESSO_NEGADO(HttpStatus.FORBIDDEN, "Seu perfil não permite esta ação"),
    CSRF_INVALIDO(HttpStatus.FORBIDDEN, "Token CSRF ausente ou inválido"),
    NAO_ENCONTRADO(HttpStatus.NOT_FOUND, "Recurso não encontrado"),
    MUITAS_TENTATIVAS(HttpStatus.TOO_MANY_REQUESTS, "Muitas tentativas. Aguarde antes de tentar novamente"),
    REQUISICAO_INVALIDA(HttpStatus.BAD_REQUEST, "Requisição inválida"),
    ERRO_INTERNO(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno");

    private final HttpStatus status;
    private final String mensagem;

    CodigoErro(HttpStatus status, String mensagem) {
        this.status = status;
        this.mensagem = mensagem;
    }

    public HttpStatus status() {
        return status;
    }

    public String mensagem() {
        return mensagem;
    }
}
