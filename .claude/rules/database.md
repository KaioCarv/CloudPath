---
paths:
  - "backend/src/main/resources/db/**"
  - "infra/postgres/**"
---
# Banco

- Migration aplicada é imutável: corrija com uma nova.
- Tabela com dados de organização: `organizacao_id not null`, `ENABLE` e `FORCE ROW LEVEL SECURITY`, política `isolamento_organizacao` e FK composta para o pai. Exceção: `no_decisao` e `transicao` herdam a organização do modelo (ADR 0006).
- Conceda a `cloudpath_app` só o necessário, tabela por tabela.
- Função `SECURITY DEFINER`: dona `cloudpath_auth`, `search_path` vazio, nomes qualificados, `EXECUTE` revogado de PUBLIC.
- Imutabilidade: trigger que cubra UPDATE, DELETE e, em conteúdo congelado, INSERT.
- Toda garantia do banco tem teste com SQL direto usando `cloudpath_app`.
