# Arquitetura

Estado: incremento 3. Decisões em [docs/decisions](../decisions/).

## Contêineres

```mermaid
flowchart LR
  P[Pessoa] -->|navegador| N[frontend: nginx sem root<br/>SPA React e proxy]
  N -->|/api, rede interna| B[backend: Spring Boot]
  B -->|cloudpath_app| D[(PostgreSQL 18)]
  B -.->|cloudpath_owner, só Flyway e semente| D
  B -->|SMTP| M[servidor de e-mail<br/>Mailpit no ambiente local]
```

SPA e API compartilham a origem. Por isso não há CORS habilitado, e os cookies usam `SameSite=Strict`.

## Módulos

```mermaid
flowchart TD
  identity[identity<br/>sessão, usuários, segurança web] --> audit[audit<br/>trilha de inserção]
  identity --> shared
  inventory[inventory<br/>sistemas, tecnologias, dependências] --> audit
  inventory --> shared
  audit --> shared[shared<br/>erros, correlação, organização, paginação]
```

`ArquiteturaTest` verifica: `shared` não conhece módulos; `inventory` não conhece `identity`; `domain` não depende de Spring; `web` não acessa persistência; não há ciclos.

## Sessão

```mermaid
sequenceDiagram
  participant N as Navegador
  participant A as API
  participant B as Banco
  N->>A: POST /api/auth/login, com CSRF
  A->>A: reserva tentativa (429 se esgotada)
  A->>B: auth_buscar_credencial(e-mail)
  A->>A: Argon2id, também para conta inexistente
  A->>B: grava hashes e auditoria, na organização
  A-->>N: cookies de acesso (10 min) e renovação
  N->>A: GET, com acesso expirado
  A-->>N: 401 NAO_AUTENTICADO
  N->>A: POST /api/auth/refresh, um por vez
  A->>B: consome o token
  alt primeiro uso ou repetição em até 10 s
    A-->>N: novo par
  else repetição posterior
    A->>B: revoga a família e audita
    A-->>N: 401
  end
```

## Senha por link de uso único

Convite e redefinição usam o mesmo mecanismo ([ADR 0009](../decisions/0009-senha-por-link-de-uso-unico.md)).

```mermaid
sequenceDiagram
  participant N as Navegador
  participant A as API
  participant B as Banco
  participant E as E-mail
  N->>A: POST /api/auth/senha/solicitar
  A-->>N: 202, sem consultar a conta
  A->>B: em segundo plano: invalida o link anterior e grava o novo hash
  A->>E: link com o token no fragmento da URL
  N->>A: POST /api/auth/senha/redefinir (token e senha)
  A->>B: auth_buscar_token_senha(hash)
  A->>A: política de senha (recusa não consome o link)
  A->>B: uma transação: grava a senha, consome o link, revoga sessões, audita
  A-->>N: 204
  A->>E: aviso de senha definida
```

Login e renovação bloqueiam a linha do usuário ao criar a sessão. Assim, uma troca de senha ou desativação simultânea nunca deixa sessão para trás.

## Inventário

- **Situação:** `sistema_situacao` é uma visão. Hoje devolve sempre `SEM_AVALIACAO`; as migrations das avaliações (I5) e da revisão (I6) a redefinem com a avaliação criada por último, segundo a [D5](../PLANO.md#9-decisões-da-dupla). Assim, `inventory` não depende de `assessment`, e o valor nunca fica desatualizado.
- **Exclusão:** é lógica e bloqueia a linha do sistema. Criar vínculo bloqueia origem e destino em modo compartilhado. As duas operações se excluem, e nenhuma dependência aponta para sistema excluído. A recusa lista os dependentes. As dependências de que o excluído é a origem continuam gravadas e deixam de ser exibidas.
- **Itens:** tecnologia e dependência só são alcançadas pela rota do próprio sistema. A auditoria registra o sistema, pois o item pode ser apagado.

## Requisição autenticada

1. `CorrelacaoFilter` cria o identificador que liga resposta, log e auditoria.
2. `SessaoFilter` transforma o cookie em identidade. A organização vem daí.
3. `@PreAuthorize` verifica o perfil (403).
4. `TransacaoComOrganizacao` informa a organização ao PostgreSQL.
5. RLS filtra as linhas. O que está fora do escopo não existe (404).
