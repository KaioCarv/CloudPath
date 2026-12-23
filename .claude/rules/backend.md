---
paths:
  - "backend/src/**/*.java"
---
# Backend

- Controller fino: valida DTO, chama um caso de uso e devolve DTO. Nunca expor entidade JPA.
- Todo endpoint não público declara `@PreAuthorize`. `AutorizacaoRotasTest` falha se faltar.
- A organização vem de `ContextoOrganizacao`, nunca do corpo, da rota ou de parâmetro.
- Recurso não encontrado no escopo: lançar `RecursoNaoEncontradoException` (404).
- Erros sempre em `application/problem+json`, com um valor de `CodigoErro`.
- Operação de negócio em `@Transactional` na camada `application`. Ação relevante chama `RegistroAuditoria` na mesma transação.
- `domain` não importa Spring. `decisionmodel.domain` também não importa JPA. `ArquiteturaTest` verifica.
- Horários: `Instant` em UTC, obtidos do `Clock` injetado.
