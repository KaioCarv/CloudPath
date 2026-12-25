# Arquitetura

Estado: incremento 7. Decisões em [docs/decisions](../decisions/).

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
  decisionmodel[decisionmodel<br/>modelos e motor de decisão] --> audit
  decisionmodel --> shared
  assessment[assessment<br/>avaliações e recomendação] --> inventory
  assessment --> decisionmodel
  assessment --> audit
  assessment --> shared
  review[review<br/>revisão, pré-requisitos e relatório] --> assessment
  review --> decisionmodel
  review --> audit
  review --> shared
  retention[retention<br/>limpeza diária] --> audit
  retention --> shared
  audit --> shared[shared<br/>erros, correlação, organização, paginação]
```

`ArquiteturaTest` verifica: `shared` não conhece módulos; `inventory` e `decisionmodel` não conhecem `identity` nem `assessment`; `assessment` e `review` não usam a persistência dos outros módulos; nenhum módulo conhece `review`; `retention` só conhece `audit` e `shared`; `domain` não depende de Spring; o motor só usa a biblioteca padrão do Java; `web` não acessa persistência; não há ciclos.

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

Quem está com a sessão aberta troca a senha em `POST /api/auth/senha/alterar`, informando a atual. A transação grava a senha, invalida links pendentes, revoga todas as sessões, audita e abre uma nova para quem trocou.

Login e renovação bloqueiam a linha do usuário ao criar a sessão. Assim, uma troca de senha ou desativação simultânea nunca deixa sessão para trás.

## Inventário

- **Situação:** `sistema_situacao` é uma visão. Devolve a situação da avaliação criada por último, segundo a [D5](../PLANO.md#9-decisões-da-dupla). A regra de cada avaliação está em outra visão, `avaliacao_situacao`, que também serve ao filtro da lista. Assim, `inventory` não depende de `assessment`, e o valor nunca fica desatualizado.
- **Exclusão:** é lógica e bloqueia a linha do sistema. Criar vínculo bloqueia origem e destino em modo compartilhado. As duas operações se excluem, e nenhuma dependência aponta para sistema excluído. A recusa lista os dependentes. As dependências de que o excluído é a origem continuam gravadas e deixam de ser exibidas.
- **Itens:** tecnologia e dependência só são alcançadas pela rota do próprio sistema. A auditoria registra o sistema, pois o item pode ser apagado.

## Modelo e motor de decisão

```mermaid
flowchart LR
  B[(modelo_decisao<br/>no_decisao<br/>transicao)] --> R[ModeloRepository]
  R --> G[GrafoDecisao]
  G --> V[ValidadorGrafo]
  V -->|sem problemas| M[MotorDecisao]
  Q[respostas] --> M
  M --> C[CONCLUIDA<br/>estratégia e caminho]
  M --> P[PENDENTE<br/>caminho e próximo critério]
```

- **A árvore é dado.** O motor não conhece nenhum critério: segue as transições a partir do nó inicial. É um grafo acíclico, e um nó pode ter várias entradas.
- **Só o caminho conta.** Respostas de critérios fora dele não são lidas. DESCONHECIDO e ausência de resposta param a execução e nunca valem NÃO.
- **Só modelo publicado executa.** `MotorDecisaoService` trata rascunho como inexistente, e o motor recusa grafo inválido.
- **Edição em bloco.** O rascunho é enviado como tabela, um critério por linha, e a árvore é substituída por inteiro na mesma transação. A validação aponta todos os problemas de uma vez.
- **Persistência com SQL.** O módulo usa `JdbcClient` em vez de JPA: o domínio não tem anotações, e nós e transições são lidos e gravados sempre em conjunto.
- **Escopo e imutabilidade:** [ADR 0006](../decisions/0006-escopo-dos-modelos.md) e [ADR 0005](../decisions/0005-imutabilidade-no-banco.md).

## Avaliação

```mermaid
sequenceDiagram
  participant N as Navegador
  participant A as assessment
  participant M as motor
  participant B as Banco
  N->>A: PUT /avaliacoes/{id}/respostas/{dc}, com versao
  A->>B: bloqueia a avaliação e lê as respostas vigentes
  A->>M: caminho atual
  A->>A: autor, rascunho, critério no caminho
  opt o valor mudou
    A->>B: invalida as respostas posteriores
  end
  A->>B: grava a resposta e a auditoria
  A->>M: novo caminho
  A-->>N: caminho e próximo critério, ou estratégia
```

- **A ordem vem do motor.** `Questionario` só aceita o próximo critério ou um que esteja no caminho. A interface não conhece a árvore: exibe o que a API devolve.
- **Mudança de resposta (RN03).** Tudo o que vem depois deixa de valer, mesmo que o novo caminho volte ao mesmo critério. O texto é guardado e mostrado, sem preencher a resposta. Mudar só justificativa ou evidência não invalida nada.
- **Conclusão.** Exige a declaração sobre restrição legal ou contratual, que não influencia a árvore. Uma transação grava a declaração, a recomendação, o caminho e o retrato do ativo, e congela a avaliação. O banco recusa conclusão sem recomendação e o inverso.
- **Leitura depois de concluída.** Vale o caminho gravado, não uma nova execução.
- **Consultas com junção.** A listagem lê os nomes de sistema, autor e modelo por SQL, só para exibição. Regras desses módulos são usadas por meio dos serviços deles.

## Revisão e relatório

```mermaid
flowchart LR
  A[avaliação concluída<br/>restrição, caminho e estratégia] --> R[RegrasDeAprovacao]
  E[estratégia que o gestor<br/>vai aprovar] --> R
  R --> X{pré-requisitos<br/>registrados?}
  X -->|não| P[409, com as pendências]
  X -->|sim| V[(revisao<br/>nova linha)]
```

- **Regras em um só lugar.** `RegrasDeAprovacao` diz o que cada estratégia exige ([ADR 0007](../decisions/0007-pre-requisitos-de-aprovacao.md)). A interface mostra o que a API devolve.
- **Só inserção.** Revisões e pré-requisitos não mudam. Vale o último registro, e a situação da aprovação é calculada na leitura.
- **Concorrência.** O gestor informa quantas revisões viu. Se duas chegarem juntas, disputam o mesmo número, e o banco grava só uma.
- **Relatório.** Uma rota devolve o JSON completo. A página imprimível, o arquivo JSON e a comparação usam essa mesma resposta, sem gerar PDF no servidor (D6).

## Limpeza diária

- **Quando.** A API verifica a cada 15 minutos se falta a limpeza do dia, que vale a partir das 3h. Não depende de a máquina estar ligada nesse horário.
- **Como.** Para cada organização: define a organização na transação, reserva a trava, apaga por funções do banco, audita e grava `execucao_retencao`. A falha de uma não afeta as outras.
- **Prazos e regras:** [ADR 0010](../decisions/0010-retencao-e-limpeza.md).

## Requisição autenticada

1. `CorrelacaoFilter` cria o identificador que liga resposta, log e auditoria.
2. `SessaoFilter` transforma o cookie em identidade. A organização vem daí.
3. `@PreAuthorize` verifica o perfil (403).
4. `TransacaoComOrganizacao` informa a organização ao PostgreSQL.
5. RLS filtra as linhas. O que está fora do escopo não existe (404).
