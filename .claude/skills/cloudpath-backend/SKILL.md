---
name: cloudpath-backend
description: Implementa casos de uso e APIs do CloudPath em Spring Boot. Use ao criar ou alterar endpoint, serviço, DTO ou regra no backend.
---
# Backend

1. Parta dos IDs e do contrato na seção 5 do plano.
2. Escreva o teste de integração com sucesso, 401, 403, 404 cruzado e conflito, quando houver.
3. Implemente de dentro para fora: domínio, caso de uso transacional, persistência, controller.
4. Declare `@PreAuthorize` com os perfis da matriz do PDF (seção 5).
5. Audite ações relevantes, sem dados sensíveis.
6. Atualize o contrato: `./mvnw test -Dtest=ContratoOpenApiTest -Datualizar.contrato=true` e revise a diferença.
7. Execute `./mvnw verify`.

**Checklist:** DTO com limites de tamanho; paginação máxima 100; sem N+1; `versao` em alterações; erros RFC 9457.

**Resultado:** endpoint testado e contrato em `docs/api/openapi.json` atualizado.
