# Modelo de dados

Estado: incremento 7, migrations `V1` a `V8`. O modelo completo do MVP está no [plano](../PLANO.md#4-modelo-de-dados).

```mermaid
erDiagram
  organizacao ||--o{ usuario : possui
  organizacao ||--o{ auditoria : registra
  organizacao ||--o{ execucao_retencao : registra
  usuario ||--o{ usuario_perfil : acumula
  usuario ||--o{ sessao : abre
  usuario ||--o{ token_redefinicao : recebe
  organizacao ||--o{ sistema : possui
  sistema ||--o{ tecnologia_sistema : usa
  sistema ||--o{ dependencia : origem
  sistema |o--o{ dependencia : destino
  organizacao |o--o{ modelo_decisao : "possui, exceto o global"
  modelo_decisao |o--o{ modelo_decisao : "é base de"
  modelo_decisao ||--o{ no_decisao : contem
  modelo_decisao ||--o{ transicao : contem
  no_decisao ||--o{ transicao : "origem e destino"
  sistema ||--o{ avaliacao : recebe
  usuario ||--o{ avaliacao : "é autor de"
  modelo_decisao ||--o{ avaliacao : orienta
  avaliacao ||--o{ resposta : registra
  no_decisao ||--o{ resposta : "é respondido em"
  avaliacao ||--o| recomendacao : gera
  avaliacao ||--o{ pre_requisito_aprovacao : recebe
  usuario ||--o{ pre_requisito_aprovacao : registra
  recomendacao ||--o{ revisao : recebe
  usuario ||--o{ revisao : registra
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
  modelo_decisao {
    uuid id PK
    uuid organizacao_id FK "nulo: modelo global"
    varchar identificador UK "por organização"
    varchar descricao
    uuid modelo_base_id FK "nulo só no original"
    varchar status "RASCUNHO ou PUBLICADO"
    uuid no_inicial_id FK
    timestamptz publicado_em
    bigint versao
  }
  no_decisao {
    uuid id PK
    uuid modelo_id FK
    varchar tipo "CRITERIO ou ESTRATEGIA"
    varchar codigo "DC1 a DC999, ou a estratégia"
    varchar dimensao "só critério"
    varchar pergunta "só critério"
    varchar estrategia "só folha"
  }
  transicao {
    uuid id PK
    uuid modelo_id FK
    uuid origem_no_id FK
    varchar resposta "SIM ou NAO"
    uuid destino_no_id FK
  }
  avaliacao {
    uuid id PK
    uuid organizacao_id FK
    uuid sistema_id FK
    uuid modelo_id FK
    uuid autor_id FK
    varchar status "RASCUNHO ou CONCLUIDA"
    jsonb snapshot_ativo "da criação; depois, da conclusão"
    varchar restricao_conhecida "SIM, NAO ou NAO_VERIFICADA; nula no rascunho e antes da V6"
    varchar restricao_descricao "só com SIM"
    timestamptz criada_em
    timestamptz atualizada_em
    timestamptz concluida_em
    bigint versao
  }
  resposta {
    uuid id PK
    uuid organizacao_id FK
    uuid avaliacao_id FK
    uuid modelo_id FK
    uuid no_id FK "um por avaliação"
    varchar valor "SIM, NAO ou DESCONHECIDO"
    varchar justificativa "opcional"
    varchar evidencia "opcional"
    timestamptz respondida_em
    timestamptz invalidada_em "preenchida: não vale no motor"
  }
  recomendacao {
    uuid id PK
    uuid organizacao_id FK
    uuid avaliacao_id FK, UK
    varchar estrategia
    jsonb caminho_json "critério e resposta, na ordem"
    text justificativa "descreve o caminho"
    timestamptz criada_em
  }
  pre_requisito_aprovacao {
    uuid id PK
    uuid organizacao_id FK
    uuid avaliacao_id FK
    varchar tipo "ANALISE_RESTRICAO, PLANO_DESATIVACAO ou VERIFICACAO_DEPENDENCIAS"
    varchar descricao
    varchar evidencia "opcional"
    uuid responsavel_id FK
    timestamptz registrado_em "vale o último de cada tipo"
  }
  revisao {
    uuid id PK
    uuid organizacao_id FK
    uuid recomendacao_id FK
    integer numero UK "por recomendação; vale o maior"
    uuid gestor_id FK
    varchar decisao "CONFIRMA ou DIVERGE"
    varchar estrategia_alternativa "só ao divergir"
    varchar motivo "obrigatório ao divergir"
    timestamptz revisada_em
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
  execucao_retencao {
    uuid id PK
    uuid organizacao_id FK
    date dia UK "com organização e situação"
    varchar situacao "CONCLUIDA ou FALHA"
    timestamptz executada_em
    integer auditoria_dias "prazo aplicado; idem para sessão, sistema e link de senha"
    integer auditorias_removidas "nulo na falha; idem para sessão, sistema e link de senha"
  }
```

## Garantias do banco

| Garantia | Mecanismo |
|---|---|
| Isolamento | RLS com `FORCE` em todas as tabelas. Sem organização definida, nenhuma linha |
| Vínculo entre tabelas | FK composta com `organizacao_id` |
| Leitura antes do login | `auth_buscar_credencial`, `auth_buscar_sessao` e `auth_buscar_token_senha`, com uma linha no máximo |
| Um link de senha vigente por pessoa | Índice único parcial em `token_redefinicao` |
| Link de senha encerrado não volta a valer; vencido não é usado (D15) | Trigger e CHECK em `token_redefinicao` |
| Dependência só na mesma organização (RN09) | FKs compostas de origem e destino |
| Um único destino, diferente da origem | CHECK em `dependencia` |
| Valores e obrigatoriedade (D13) | `not null` e CHECK em `sistema`, `tecnologia_sistema` e `dependencia` |
| Situação da avaliação e do sistema | Visões `avaliacao_situacao` e `sistema_situacao`, com `security_invoker` para manter o RLS |
| Modelo global visível e somente leitura (D1) | Política `leitura_global`, só de SELECT; organização nos nós e transições vem do modelo ([ADR 0006](../decisions/0006-escopo-dos-modelos.md)) |
| Modelo publicado imutável | Triggers em `modelo_decisao`, `no_decisao` e `transicao`, que valem também para o dono e para TRUNCATE |
| Publicação e edição simultâneas | O trigger de conteúdo bloqueia a linha do modelo em modo compartilhado |
| Transição só entre nós do mesmo modelo, uma por resposta | FKs compostas e índice único |
| Avaliação só de modelo publicado e visível (RN01) | Trigger de inserção em `avaliacao` |
| Avaliação de sistema e autor da mesma organização | FKs compostas |
| Resposta só a critério do modelo da avaliação (RN10) | FKs compostas com `modelo_id`; trigger recusa nó de estratégia |
| Avaliação concluída imutável, com respostas e recomendação (RN04) | Triggers, que valem também para o dono e para TRUNCATE |
| Conclusão e recomendação só existem juntas | Trigger na conclusão e outro, verificado no fim da transação, na recomendação |
| Resposta e conclusão simultâneas | O trigger de conteúdo bloqueia a linha da avaliação em modo compartilhado |
| Conclusão com declaração sobre restrição (D3) | Trigger na conclusão; CHECK exige a descrição com SIM, e só nesse caso |
| Divergência com motivo e alternativa diferente da recomendada (RN05) | CHECK e trigger em `revisao` |
| Autor não revisa nem analisa a restrição (RN11) | Triggers em `revisao` e `pre_requisito_aprovacao` |
| Revisões e pré-requisitos só de inserção | Triggers, que valem também para o dono e para TRUNCATE, e ausência de permissão |
| Revisões simultâneas não se sobrepõem | UNIQUE de recomendação e número |
| Auditoria sem alteração | Triggers, que valem também para o dono, e ausência de permissão. A exclusão só ocorre pela limpeza e nunca de registro com menos de 30 dias |
| Limpeza por retenção só na organização definida, com prazo mínimo (D10, D15) | Funções `expurgar_auditoria`, `expurgar_sessoes`, `expurgar_sistemas` e `expurgar_links_senha`, sujeitas ao RLS ([ADR 0010](../decisions/0010-retencao-e-limpeza.md)) |
| Sistema com avaliação nunca é apagado | Condição em `expurgar_sistemas` e FK de `avaliacao` |
| Registro da limpeza único por dia e só de inserção | UNIQUE e trigger em `execucao_retencao` |
| Privilégio mínimo | `cloudpath_app` só lê organizações. Cria usuário sem senha, não o apaga nem o muda de organização. Em `sessao` e `token_redefinicao`, altera apenas uso e revogação. Não apaga sistemas nem muda o sistema de uma tecnologia ou a origem de uma dependência. Não apaga modelos nem muda a organização ou a base deles. Não apaga avaliações, respostas ou recomendações nem muda sistema, modelo ou autor de uma avaliação |

As linhas de `execucao_retencao` anteriores à `V8` não têm os valores de link de senha.

A busca por nome usa a extensão `unaccent`, incluída na imagem do PostgreSQL.

Duas regras são verificadas pela aplicação, não pelo banco: ciclo, alcance e completude da árvore, antes de publicar; e a presença dos pré-requisitos, antes de aprovar (RN06 e RN07, [ADR 0007](../decisions/0007-pre-requisitos-de-aprovacao.md)).

`ator_id` fica vazio quando a ação não prova identidade, como login recusado. O alvo vai em `recurso_id`.
