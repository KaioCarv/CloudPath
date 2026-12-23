# ADR 0008: Versões da stack

- **Estado:** Aceito em 2026-12-22, com a aprovação do plano
- **Relacionados:** RNF08, RNF11, RNF14

**Decisão.** Versões estáveis consultadas no Maven Central e no npm em 2026-12-22, fixadas em `pom.xml` e `package-lock.json`.

| Escolha | Motivo |
|---|---|
| Spring Boot 4.2.1 | Linha estável atual, compatível com Java 21 |
| JUnit 6.1 (gerenciado pelo Boot) | O Prompt Mestre cita JUnit 5; a API Jupiter é a mesma |
| jqwik 1.10.2 | Compilado para JUnit Platform 1.14; execução com 6.1.3 verificada |
| PostgreSQL 18 | A versão 19 tinha um mês |
| TypeScript 6.0.3 | `typescript-eslint` 8.77 exige versão inferior a 6.1 |
| ESLint 9 | `eslint-plugin-jsx-a11y` 6.10 não declara suporte ao 10 |
| jsdom 29.1.1 | A partir da 30, exige Node 24.15; o ambiente tem 24.11 |
| nginx 1.30.9 | Linha estável, com as correções de segurança publicadas até 2026-12-09 |
| Node 24 | Atende às exigências de Vite, Vitest e React Router |

Os números 0006 (escopo dos modelos) e 0007 (pré-requisitos de aprovação) estão reservados às decisões D1 e D3.
