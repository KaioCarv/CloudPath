# Erros da API

Formato `application/problem+json` (RFC 9457):

```json
{
  "status": 400,
  "title": "Dados inválidos",
  "codigo": "DADOS_INVALIDOS",
  "correlacaoId": "aeee9f65-7c0f-4113-a1a6-0824c8a99a47",
  "camposInvalidos": [{ "campo": "email", "mensagem": "deve ser um endereço de e-mail bem formado" }]
}
```

| Código | HTTP | Quando |
|---|---|---|
| `DADOS_INVALIDOS` | 400 | Validação de campos ou parâmetros, inclusive senha atual incorreta. Traz `camposInvalidos` |
| `REQUISICAO_INVALIDA` | 4xx | Corpo malformado, tipo incorreto, método ou mídia não aceitos |
| `CREDENCIAIS_INVALIDAS` | 401 | Login recusado, por qualquer motivo |
| `NAO_AUTENTICADO` | 401 | Sessão ausente, expirada ou revogada. O cliente pode tentar renovar |
| `ACESSO_NEGADO` | 403 | Perfil sem permissão |
| `CSRF_INVALIDO` | 403 | Cabeçalho `X-XSRF-TOKEN` ausente ou incorreto |
| `NAO_ENCONTRADO` | 404 | Inexistente ou de outra organização. Também rascunho de modelo, para quem não é administrador |
| `LINK_INVALIDO` | 400 | Link de senha inexistente, expirado, usado, substituído ou de conta desativada. Não informa qual |
| `CONFLITO_DE_VERSAO` | 409 | `versao` diferente da atual. Recarregue antes de repetir |
| `EMAIL_EM_USO` | 409 | E-mail já cadastrado, em qualquer organização |
| `ULTIMO_ADMINISTRADOR` | 409 | A mudança deixaria a organização sem administrador ativo com senha |
| `CONVITE_NAO_APLICAVEL` | 409 | Usuário desativado ou que já definiu a senha |
| `SISTEMA_EM_USO` | 409 | Exclusão de sistema do qual outro depende. Traz `dependentes`: `id` e `nome` de cada um, sem repetição e em ordem de nome |
| `MODELO_PUBLICADO` | 409 | Alteração ou publicação de modelo já publicado, inclusive o global |
| `MODELO_INVALIDO` | 409 | Publicação de árvore com problemas. Traz `problemas`: `tipo`, `no` e `mensagem` de cada um |
| `IDENTIFICADOR_EM_USO` | 409 | Identificador de modelo já usado na organização ou pelo modelo global |
| `SOMENTE_O_AUTOR` | 403 | Quem responde ou conclui não é o autor da avaliação |
| `AVALIACAO_CONCLUIDA` | 409 | Alteração ou conclusão de avaliação já concluída |
| `AVALIACAO_PENDENTE` | 409 | Conclusão com critério sem resposta ou desconhecido. Traz `proximo`, o código do critério |
| `CRITERIO_FORA_DO_CAMINHO` | 409 | O critério é do modelo, mas não está no caminho nem é o próximo |
| `AVALIACAO_NAO_CONCLUIDA` | 409 | Revisão, pré-requisito ou relatório de avaliação em rascunho |
| `AUTOR_NAO_REVISA` | 403 | O autor tenta revisar a própria avaliação ou analisar a restrição dela |
| `PRE_REQUISITO_PENDENTE` | 409 | Falta pré-requisito para aprovar a estratégia. Traz `pendencias`, os tipos que faltam |
| `SISTEMA_EXCLUIDO` | 409 | O sistema da avaliação saiu do inventário |
| `EMAIL_NAO_ENVIADO` | 503 | O servidor SMTP não aceitou o convite |
| `MUITAS_TENTATIVAS` | 429 | Limite de login, de senha atual incorreta ou de pedidos de senha. Traz `Retry-After`, em segundos |
| `ERRO_INTERNO` | 500 | Falha não prevista. Informe o `correlacaoId` |

Toda resposta traz `X-Correlacao-Id`.
