# Modelo de dados

Estado: incremento 3, migrations `V1` a `V3`. O modelo completo do MVP está no [plano](../PLANO.md#4-modelo-de-dados).

```mermaid
erDiagram
  organizacao ||--o{ usuario : possui
  organizacao ||--o{ auditoria : registra
  usuario ||--o{ usuario_perfil : acumula
  usuario ||--o{ sessao : abre
  usuario ||--o{ token_redefinicao : recebe
  organizacao ||--o{ sistema : possui
  sistema ||--o{ tecnologia_sistema : usa
  sistema ||--o{ dependencia : origem
  sistema |o--o{ dependencia : destino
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
  sistema {
    uuid id PK
    uuid organizacao_id FK
    varchar nome
    text nome_busca "calculado: sem maiúsculas nem acentos"
    varchar descricao
    varchar arquitetura "opcional"
    varchar ambiente "DESENVOLVIMENTO, HOMOLOGACAO ou PRODUCAO"
    varchar criticidade "BAIXA, MEDIA, ALTA ou CRITICA"
    timestamptz excluido_em "exclusão lógica"
    bigint versao
  }
  tecnologia_sistema {
    uuid id PK
    uuid organizacao_id FK
    uuid sistema_id FK
    varchar tipo "texto livre"
    varchar nome
    varchar versao_tecnologia "opcional"
    varchar evidencia "opcional"
    bigint versao
  }
  dependencia {
    uuid id PK
    uuid organizacao_id FK
    uuid origem_id FK
    uuid destino_id FK "ou nome_externo"
    varchar nome_externo "ou destino_id"
    varchar tipo "texto livre"
    varchar criticidade "BAIXA, MEDIA, ALTA ou CRITICA"
    varchar descricao
    bigint versao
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
| Dependência só na mesma organização (RN09) | FKs compostas de origem e destino |
| Um único destino, diferente da origem | CHECK em `dependencia` |
| Valores e obrigatoriedade (D13) | `not null` e CHECK em `sistema`, `tecnologia_sistema` e `dependencia` |
| Situação da avaliação | Visão `sistema_situacao`, com `security_invoker` para manter o RLS |
| Auditoria só de inserção | Trigger, que vale também para o dono, e ausência de permissão |
| Privilégio mínimo | `cloudpath_app` só lê organizações. Cria usuário sem senha, não o apaga nem o muda de organização. Em `sessao` e `token_redefinicao`, altera apenas uso e revogação. Não apaga sistemas nem muda o sistema de uma tecnologia ou a origem de uma dependência |

A busca por nome usa a extensão `unaccent`, incluída na imagem do PostgreSQL.

`ator_id` fica vazio quando a ação não prova identidade, como login recusado. O alvo vai em `recurso_id`.
