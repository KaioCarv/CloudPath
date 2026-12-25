# Plano de testes

| Nível | Ferramenta | O que prova |
|---|---|---|
| Unitário | JUnit, ArchUnit, jqwik | Regras puras e fronteiras |
| Integração | Spring, Testcontainers, PostgreSQL 18, Mailpit | API, permissões e garantias por SQL direto |
| Componente | Vitest, Testing Library | Estados de tela e cliente da API |
| E2E | Playwright, axe | Fluxos reais em 1280 px e 375 px |
| Segurança | Trivy, gitleaks, CodeQL, [ZAP](SEGURANCA_DINAMICA.md), [ASVS](ASVS.md) | Dependências, segredos, código, aplicação em execução |
| Carga | [k6](CARGA.md) | RNF04 |
| Restauração | [`testar-backup.sh` e `ensaiar-restauracao.sh`](../operations/BACKUP.md#testar-a-restauração), também no CI | RNF09 |
| Usabilidade | [Avaliação heurística](AVALIACAO_HEURISTICA.md), Lighthouse | RNF06, RNF07 |

## Regras

- Nome do teste cita o ID do PDF quando houver.
- Rota nova entra em `AutorizacaoRotasTest`, ou o teste falha. Rota com `{id}` ganha o teste de acesso cruzado.
- Tabela nova sem RLS faz `EsquemaTest` falhar.
- Proteção crítica é validada por sabotagem: removida em cópia temporária, o teste precisa falhar.
- O gabarito da árvore (`ArvoreWer`) é transcrito do PDF, sem ler a migration. O banco é comparado com ele.
- Falha intermitente é investigada, não repetida até passar.

## Scanners locais

Repita o Trivy para cada imagem listada por `docker compose config --images`. Prazos de correção no [ADR 0012](../decisions/0012-correcao-de-vulnerabilidades.md).

Na raiz, em shell POSIX. No Git Bash, defina antes `MSYS_NO_PATHCONV=1` e use caminho no formato `C:/...`.

```sh
docker run --rm -v "$PWD:/repo:ro" ghcr.io/gitleaks/gitleaks:v8.30.1 dir /repo --redact
docker run --rm -v "$PWD:/repo:ro" -w /repo rhysd/actionlint:1.7.12
docker run --rm -v /var/run/docker.sock:/var/run/docker.sock aquasec/trivy:0.77.0 \
  image --scanners vuln --severity HIGH,CRITICAL cloudpath-backend
```
