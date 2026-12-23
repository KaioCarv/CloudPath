# ADR 0003: Isolamento por Row-Level Security

- **Estado:** Aceito em 2026-12-22, com a aprovação do plano
- **Relacionados:** RNF02, RN09, T10, T15; PDF, seções 5 e 11

**Contexto.** O PDF admite Hibernate Filter ou RLS, sempre com FKs compostas.

**Decisão.** RLS no PostgreSQL. Quatro papéis:

| Papel | Uso |
|---|---|
| `postgres` | Só na criação do banco |
| `cloudpath_owner` | Dono do esquema; executa o Flyway |
| `cloudpath_app` | Aplicação; sem posse, sem `BYPASSRLS`, concessões por tabela |
| `cloudpath_auth` | Sem login; dono das funções usadas antes de haver organização |

- Cada transação define `app.organizacao_id` com `set_config(..., true)`, no gerenciador de transações.
- As tabelas usam `FORCE ROW LEVEL SECURITY`. Sem contexto, nenhuma linha é visível.
- Login e validação de sessão usam funções `SECURITY DEFINER` que recebem e-mail ou hash e devolvem no máximo uma linha.

**Alternativa.** Hibernate Filter: não cobre SQL nativo e depende de ativação correta em cada sessão.

**Consequências.** Consulta fora de transação não enxerga dados. Tarefas entre organizações exigirão função própria. Testes usam sempre `cloudpath_app`.
