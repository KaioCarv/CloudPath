# Resultados de testes

Somente execuções reais. Ambiente: Windows 11, Java 21.0.11, Node 24.11.1, Docker 27.4.0, PostgreSQL 18 (`postgres:18-alpine`).

## Incremento 1, 2026-12-22

| Verificação | Comando | Resultado |
|---|---|---|
| Backend | `./mvnw verify` | 70 testes, 0 falhas |
| Frontend | `npm run verificar` | Formato, lint, tipos e build sem erros; 13 testes, 0 falhas |
| E2E e axe | `npm run e2e` | 18 testes (9 em 1280 px e 9 em 375 px), 0 falhas |
| Renovação em duas abas | `npx playwright test -g "duas abas" --repeat-each=10` | 20 execuções, 0 falhas |
| Subida a partir dos arquivos versionáveis, volume e `.env` novos | `docker compose up --build -d --wait` | 3 serviços saudáveis em 41 s, com cache de camadas |
| Segredos | gitleaks 8.30.1, modo `dir` | Nenhum encontrado |
| Workflow | actionlint 1.7.12 | Sem erros |
| Imagens finais | Trivy 0.77.0, HIGH e CRITICAL | 0 nas duas |
| `pom.xml`, `package-lock.json`, Dockerfiles | Trivy 0.77.0, HIGH e CRITICAL | 0 |

### Sabotagem controlada

| Proteção removida em cópia temporária | Resultado |
|---|---|
| Organização local à transação | `conexaoReaproveitadaNaoConservaAOrganizacao` falhou |
| `@PreAuthorize` e detecção de reuso | 8 falhas |
| `FORCE` em `usuario`, trigger parcial, UPDATE em `organizacao` | 5 falhas |

Executada antes da revisão da regra de reuso.

### Defeitos encontrados e corrigidos

1. **Sessão encerrada ao recarregar durante a renovação.** Falhou em 1 de 18 no E2E do clone limpo. Causa confirmada na auditoria. Ver [ADR 0004](../decisions/0004-sessao-com-tokens-opacos.md).
2. **Vulnerabilidades críticas na imagem do nginx.** Substituída por `nginx:1.30.7-alpine-slim`, sem root e atualizada.
3. **Falta de tela para erro inesperado** no frontend.

### Não verificado

- Leitor de tela, Lighthouse e outros navegadores além do Chromium.
- Contraste e teclado: cobertos por axe, pelo percurso automatizado e pela inspeção das capturas; sem auditoria manual completa.
- Diferença de tempo entre conta existente e inexistente no login.
- ASVS, ZAP, carga e restauração de backup: I7.

## Atualização do nginx para 1.30.9, 2026-12-22

Stack isolada, com volume novo e a imagem `nginx:1.30.9-alpine-slim`.

| Verificação | Comando | Resultado |
|---|---|---|
| Subida | `docker compose up --build -d --wait` | 3 serviços saudáveis; `nginx -v` informa 1.30.9 |
| E2E e axe | `npm run e2e` | 18 testes, 0 falhas |
| Imagem do frontend | Trivy 0.77.0, HIGH e CRITICAL | 0 |
| Segredos no histórico | gitleaks 8.30.1, modo `git` | Nenhum encontrado |
| Workflow | actionlint 1.7.12 | Sem erros |
| `dependabot.yml` | Esquema `dependabot-2.0` do SchemaStore | Válido |

O CI do GitHub, com CodeQL, passou no commit `efb5d44`, anterior a esta atualização. O Dependabot está ativo; seus bloqueios seguem o [ADR 0008](../decisions/0008-versoes-da-stack.md).
