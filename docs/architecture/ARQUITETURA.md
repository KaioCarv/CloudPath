# Arquitetura

Estado: incremento 1. Decisões em [docs/decisions](../decisions/).

## Contêineres

```mermaid
flowchart LR
  P[Pessoa] -->|navegador| N[frontend: nginx sem root<br/>SPA React e proxy]
  N -->|/api, rede interna| B[backend: Spring Boot]
  B -->|cloudpath_app| D[(PostgreSQL 18)]
  B -.->|cloudpath_owner, só Flyway e semente| D
```

SPA e API compartilham a origem. Por isso não há CORS habilitado, e os cookies usam `SameSite=Strict`.

## Módulos

```mermaid
flowchart TD
  identity[identity<br/>sessão, usuários, segurança web] --> audit[audit<br/>trilha de inserção]
  identity --> shared
  audit --> shared[shared<br/>erros, correlação, organização, paginação]
```

`ArquiteturaTest` verifica: `shared` não conhece módulos; `domain` não depende de Spring; `web` não acessa persistência; não há ciclos.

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

## Requisição autenticada

1. `CorrelacaoFilter` cria o identificador que liga resposta, log e auditoria.
2. `SessaoFilter` transforma o cookie em identidade. A organização vem daí.
3. `@PreAuthorize` verifica o perfil (403).
4. `TransacaoComOrganizacao` informa a organização ao PostgreSQL.
5. RLS filtra as linhas. O que está fora do escopo não existe (404).
