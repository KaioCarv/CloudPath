---
name: cloudpath-database
description: Cria migrations, restrições, políticas RLS, triggers e consultas do CloudPath no PostgreSQL. Use ao alterar o esquema, a imutabilidade ou o isolamento entre organizações.
---
# Banco

1. Leia `docs/architecture/DADOS.md`, os ADRs 0003 e 0005 e a regra `.claude/rules/database.md`.
2. Crie `V<n>__descricao.sql` em `backend/src/main/resources/db/migration`.
3. Para cada tabela de organização, aplique: `organizacao_id`, RLS com FORCE, política, FK composta, UNIQUE de apoio e concessões mínimas.
4. Crie índices pelas consultas reais, incluindo as FKs usadas em junção.
5. Teste com SQL direto como `cloudpath_app`: sem contexto, contexto de outra organização, FK cruzada e escrita em conteúdo congelado.

**Checklist:** migration anterior intocada; `EsquemaTest` passa (exige RLS em toda tabela); ERD atualizado.

**Resultado:** migration, testes de integridade e documentação.
