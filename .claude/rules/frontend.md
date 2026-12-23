---
paths:
  - "frontend/src/**"
---
# Frontend

- Consulte `docs/design-system/DESIGN_SYSTEM.md`. Use tokens; sem cores ou medidas avulsas.
- Reutilize `components/ui`. Componentes de UI não conhecem regra de negócio.
- Dados do servidor só por TanStack Query e `lib/api.ts`, com resposta validada por Zod.
- Toda tela trata carregando, vazio, erro e sem permissão.
- Esconder um botão não é autorização: o backend decide.
- Nunca guardar token em `localStorage` ou `sessionStorage`.
- Textos em português do Brasil. Cor nunca é o único indicador de estado.
