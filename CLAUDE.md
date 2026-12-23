# CloudPath

Artefato de TCC (UNIRIO, Kaio Sena e Claudio Coelho): apoio à decisão de migração de sistemas legados à nuvem. O motor determinístico é o núcleo científico. A IA (V3) só explica e nunca decide.

## Fontes, em ordem de autoridade

1. Esclarecimentos dos autores, incluindo `docs/specification/Prompt_Mestre_CloudPath_Claude.md`
2. `docs/specification/CloudPath_Especificacao_Tecnica_v0.3.pdf` (não alterar)
3. ADRs aceitos em `docs/decisions/`

- Escopo, incrementos e decisões em aberto: `docs/PLANO.md`
- Estado de cada requisito e teste: `docs/specification/RASTREABILIDADE.md`

## Regras que não mudam sem decisão dos autores

- **DC6 = SIM → Rearchitect; DC6 = NÃO → Refactor** (ADR 0001).
- A árvore é dado versionado no banco, nunca if/else nem lógica no frontend.
- DESCONHECIDO nunca vira NÃO. Não criar pontuação, percentual de prontidão ou ranking.
- Avaliação concluída e modelo publicado são imutáveis, também no banco.
- V2 e V3 só começam com autorização, após o aceite do MVP.
- Não inventar dados, resultados ou fontes. Dados de demonstração são sintéticos e identificados.
- Sem push, deploy ou operação destrutiva sem autorização.

## Arquitetura

Monólito modular em `backend/` (Java 21, Spring Boot 4.2, PostgreSQL 18, Flyway) e SPA em `frontend/` (React 19, TypeScript 6). Módulos em `br.unirio.cloudpath.<modulo>`, com `domain`, `application`, `infrastructure` e `web` quando necessários. `shared` não depende de módulos de negócio.

Termos de negócio em português sem acento (banco, rotas, domínio); sufixos técnicos em inglês. Interface em português do Brasil.

## Comandos

| Objetivo | Diretório | Comando |
|---|---|---|
| Subir tudo | raiz | `docker compose up --build -d --wait` |
| Testes do backend (exige Docker) | `backend/` | `./mvnw verify` |
| Só testes sem banco | `backend/` | `./mvnw test -Dgroups=unitario` |
| Atualizar o contrato OpenAPI | `backend/` | `./mvnw test -Dtest=ContratoOpenApiTest -Datualizar.contrato=true` |
| Lint, tipos, testes e build | `frontend/` | `npm run verificar` |
| E2E (exige o Compose ativo) | `frontend/` | `npm run e2e` |

## Fluxo e definição de pronto

Analisar, planejar, implementar, testar, revisar segurança e usabilidade, documentar, reportar evidência real. Um item está pronto quando atende ao critério do PDF, tem permissão e validação no backend, testes executados, estados de tela tratados e matriz atualizada. VALIDADO exige evidência; registre-a em `docs/testing/RESULTADOS.md`.

Use as skills `cloudpath-*` conforme a tarefa.
