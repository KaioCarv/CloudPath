---
name: cloudpath-testing
description: Planeja, escreve e executa testes do CloudPath e registra evidência. Use ao implementar ou revisar funcionalidade e antes de marcar um item como VALIDADO.
---
# Testes

1. Identifique os T e complementares na matriz.
2. Escolha o menor nível que prova o comportamento: unitário (`@Tag("unitario")`), integração com PostgreSQL real, componente, E2E.
3. Cite o ID no nome do teste, por exemplo `T10_...`.
4. Garanta que o teste falha pelo motivo certo quando a proteção é removida.
5. Execute `./mvnw verify`, `npm run verificar` e, com o Compose ativo, `npm run e2e`.
6. Registre comando, data, ambiente e contagem em `docs/testing/RESULTADOS.md`.

**Não fazer:** apagar teste que falha, mudar o esperado sem base na especificação, usar H2, relatar teste não executado.

**Resultado:** testes, saída real e matriz atualizada, com pulados e bloqueios declarados.
