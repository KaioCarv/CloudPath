# Modelo de dados

Estado: incremento 2, migrations `V1` e `V2`. O modelo completo do MVP está no [plano](../PLANO.md#4-modelo-de-dados).

```mermaid
erDiagram
  organizacao ||--o{ usuario : possui
  organizacao ||--o{ auditoria : registra
  usuario ||--o{ usuario_perfil : acumula
  usuario ||--o{ sessao : abre
  usuario ||--o{ token_redefinicao : recebe
  organizacao {
    uuid id PK
    varchar nome
    varchar status "ATIVA ou INATIVA"
  }
  usuario {
    uuid id PK
    uuid organizacao_id FK
    varchar nome
    varchar email UK "minúsculas, único global"
    varchar senha_hash "nulo: sem senha definida"
    boolean ativo
    bigint versao
  }
  usuario_perfil {
    uuid usuario_id PK, FK
    varchar perfil PK
    uuid organizacao_id FK
  }
  sessao {
    uuid id PK
    uuid organizacao_id FK
    uuid usuario_id FK
    uuid familia_id
    varchar tipo "ACESSO ou RENOVACAO"
    bytea token_hash UK "SHA-256"
    timestamptz expira_em
    timestamptz familia_expira_em
    timestamptz usada_em
    timestamptz revogada_em
  }
  token_redefinicao {
    uuid id PK
    uuid organizacao_id FK
    uuid usuario_id FK
    varchar finalidade "CONVITE ou REDEFINICAO"
    bytea token_hash UK "SHA-256"
    timestamptz criado_em
    timestamptz expira_em
    timestamptz usado_em
    timestamptz invalidado_em
  }
  auditoria {
    uuid id PK
    uuid organizacao_id FK
    uuid ator_id FK
    varchar acao
    varchar recurso_tipo
    uuid recurso_id
    varchar correlacao_id
    timestamptz ocorrida_em
  }
```

## Garantias do banco

| Garantia | Mecanismo |
|---|---|
| Isolamento | RLS com `FORCE` em todas as tabelas. Sem organização definida, nenhuma linha |
| Vínculo entre tabelas | FK composta com `organizacao_id` |
| Leitura antes do login | `auth_buscar_credencial`, `auth_buscar_sessao` e `auth_buscar_token_senha`, com uma linha no máximo |
| Um link de senha vigente por pessoa | Índice único parcial em `token_redefinicao` |
| Auditoria só de inserção | Trigger, que vale também para o dono, e ausência de permissão |
| Privilégio mínimo | `cloudpath_app` só lê organizações. Cria usuário sem senha, não o apaga nem o muda de organização. Em `sessao` e `token_redefinicao`, altera apenas uso e revogação |

`ator_id` fica vazio quando a ação não prova identidade, como login recusado. O alvo vai em `recurso_id`.
