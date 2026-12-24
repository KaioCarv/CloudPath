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
    CONFLITO_DE_VERSAO(HttpStatus.CONFLICT, "O registro foi alterado por outra pessoa. Recarregue e tente novamente"),
    EMAIL_EM_USO(HttpStatus.CONFLICT, "Este e-mail já está em uso"),
    ULTIMO_ADMINISTRADOR(HttpStatus.CONFLICT, "A organização precisa manter ao menos um administrador ativo"),
    CONVITE_NAO_APLICAVEL(HttpStatus.CONFLICT, "O convite só pode ser enviado a usuário ativo e ainda sem senha"),
    SISTEMA_EM_USO(HttpStatus.CONFLICT, "Outros sistemas dependem deste. Remova essas dependências antes de excluir"),
    MODELO_PUBLICADO(HttpStatus.CONFLICT, "Modelo publicado não pode ser alterado. Crie uma nova versão"),
    MODELO_INVALIDO(HttpStatus.CONFLICT, "A árvore tem problemas que impedem a publicação"),
    IDENTIFICADOR_EM_USO(HttpStatus.CONFLICT, "Já existe um modelo com este identificador"),
    SOMENTE_O_AUTOR(HttpStatus.FORBIDDEN, "Só quem criou a avaliação pode alterá-la"),
    AVALIACAO_CONCLUIDA(HttpStatus.CONFLICT, "Avaliação concluída não pode ser alterada"),
    AVALIACAO_PENDENTE(HttpStatus.CONFLICT, "Ainda há critério sem resposta conclusiva no caminho"),
    CRITERIO_FORA_DO_CAMINHO(HttpStatus.CONFLICT, "O critério não faz parte do caminho atual da avaliação"),
    SISTEMA_EXCLUIDO(HttpStatus.CONFLICT, "O sistema avaliado foi excluído do inventário"),
    AVALIACAO_NAO_CONCLUIDA(HttpStatus.CONFLICT, "A avaliação ainda não foi concluída"),
    AUTOR_NAO_REVISA(HttpStatus.FORBIDDEN, "Quem criou a avaliação não pode revisá-la nem analisar a restrição dela"),
    PRE_REQUISITO_PENDENTE(HttpStatus.CONFLICT, "Há pré-requisito pendente para aprovar esta estratégia"),
    LINK_INVALIDO(HttpStatus.BAD_REQUEST, "Link inválido, expirado ou já utilizado"),
    EMAIL_NAO_ENVIADO(HttpStatus.SERVICE_UNAVAILABLE, "Não foi possível enviar o e-mail. Tente novamente mais tarde"),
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
