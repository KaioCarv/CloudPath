# Plano de implementação do CloudPath

- **Estado:** APROVADO em 2026-12-22. I1 concluído, com D11 e D12 conforme recomendado. I2 autorizado em 2026-12-23, com D7 aprovada. I3 autorizado em 2026-12-23, com D5 aprovada e D13 definida pelos autores. I4 autorizado em 2026-12-24, com D1 aprovada. I5 autorizado em 2026-12-24, com D4 aprovada. I6 autorizado em 2026-12-24, com D3 e D6 aprovadas. I7 autorizado em 2026-12-24, com D10 definida pelos autores. D14 a D18, decididas na mesma data, encerraram as pendências do I7. O aceite do MVP cabe aos autores
- **Data:** 2026-12-22
- **Base:** PDF v0.3, Prompt Mestre e [ADR 0001](decisions/0001-dc6-rearchitect-refactor.md)
- **Requisitos e testes:** [matriz de rastreabilidade](specification/RASTREABILIDADE.md)

## 1. Situação inicial

O diretório contém apenas o PDF e o Prompt Mestre. Não há código, Git, `CLAUDE.md` nem outra configuração a preservar.

| Item do ambiente | Situação | Efeito |
|---|---|---|
| Java 21.0.11, Node 24.11.1, npm 11.15, Git 2.43, `gh` | Disponíveis | Atendem à stack proposta |
| Maven | Ausente | O Maven Wrapper resolve |
| Docker 27.4, Compose 2.31 | Instalados, com o serviço parado | Precisa estar ativo para PostgreSQL e Testcontainers |
| Disco C: | 11 GB livres (96% ocupado) | Risco para imagens Docker, navegadores do Playwright e scanners |
| Pasta do projeto | Dentro do OneDrive | Sincronizaria `node_modules` e `target`, com risco de lentidão e arquivos travados |
| k6 | Ausente | Necessário só no I7; pode rodar em contêiner |

## 2. Lacunas e inconsistências da especificação

"Proposta" indica a solução recomendada. As que alteram regra ou escopo viram decisões da dupla na seção 9.

| # | Achado | Proposta |
|---|---|---|
| L1 | `modelo_decisao` não tem organização, mas o administrador é restrito à sua. Como está, o admin de uma organização publicaria modelos para todas | D1 |
| L2 | RN06 fala em restrição "conhecida", mas DC11 aparece em só 2 dos 16 caminhos. Nos outros 14, a árvore não pergunta sobre restrição contratual | D3: declaração de restrições fora da árvore |
| L3 | RN07 exige plano de desativação no MVP; o módulo de planos é V2. O gestor também pode divergir *para* Retire | D3: pré-requisitos mínimos, válidos para a estratégia aprovada |
| L4 | RF05 filtra por status, mas `sistema` não tem esse campo nem valores definidos | D5 |
| L5 | RF04 exige descrição da dependência; a entidade não a contém | Adicionar `descricao` |
| L6 | Não há entidade para sessão ou refresh token | Adicionar `sessao` |
| L7 | A seção 2 atribui ao admin gerenciar a organização, sem rota nem linha na matriz de permissões | Criar organizações por seed ou comando operacional; sem rota no MVP |
| L8 | O login não informa organização, e a unicidade do e-mail não está definida | E-mail único global, sem distinção de maiúsculas |
| L9 | Não há definição de senha inicial nem de envio de e-mail | D7 |
| L10 | Os estados da avaliação não estão enumerados | Seção 4.2 |
| L11 | Não está dito se outro analista pode continuar uma avaliação. Se puder, quem respondeu sem ser autor poderia revisar, contornando RN11 | D4 |
| L12 | Faltam rotas: usuário atual, CSRF, ativos (exclusão, tecnologias, dependências), detalhe e listas de avaliação, edição de modelo, troca da própria senha | Seção 5. A consulta da auditoria saiu do MVP (D18) |
| L13 | As restrições do PDF não cobrem alteração de respostas e recomendações, nem INSERT em conteúdo congelado | Triggers estendidos, como pede o Prompt Mestre |
| L14 | O PDF não lista FK composta de avaliação para sistema | Adicionar, para impedir avaliação de ativo alheio |
| L15 | RNF06 pede progresso, mas o caminho varia | Mostrar critérios respondidos e trilha, sem percentual |
| L16 | Formato do relatório não definido | D6 |
| L17 | A matriz não cobre riscos, planos, dashboard, CSV e fontes de IA | D8. Até lá, acesso negado |
| L18 | Participantes do estudo não são usuários, e nada diz como operam a ferramenta | D9 |
| L19 | "Exportar (autorizado)" não define quem autoriza | D9 |
| L20 | Prazos de retenção não definidos | D10, D15 e D16, decididas ([ADR 0010](decisions/0010-retencao-e-limpeza.md), [ADR 0011](decisions/0011-backup-cifrado.md)) |
| L21 | O PDF não define os valores de ambiente, criticidade e tipos, nem quais campos do ativo são obrigatórios | D13 |
| L22 | Não está dito o que ocorre ao excluir um ativo do qual outros dependem | D13. A exclusão é recusada (409), com a lista dos dependentes |
| L23 | `versao`, em `tecnologia_sistema`, colide com o controle de concorrência | Versão da tecnologia chama-se `versao_tecnologia`; `versao` é sempre o controle otimista |
| L24 | Pelo mesmo motivo, o nome da versão do modelo colide com `versao` | Chama-se `identificador` |
| L25 | A tabela de critérios tem dimensão e pergunta, mas a entidade do nó não detalha os dois campos | `no_decisao` guarda `dimensao` e `pergunta`, obrigatórias em critério |
| L26 | O PDF não diz de onde parte uma nova versão nem como registrar o motivo da mudança | Parte da cópia de uma versão publicada (`modelo_base_id`), com descrição obrigatória |
| L27 | Não há regra para excluir rascunho de modelo | Sem exclusão no MVP. O rascunho só é visível ao administrador |
| L28 | O PDF não define o conteúdo de `recomendacao.justificativa` | Texto fixo que descreve o caminho e a estratégia. As justificativas do analista ficam nas respostas |
| L29 | RN03 não diz se um critério que continua no novo caminho mantém a resposta | Não mantém: tudo o que vem depois da mudança precisa ser confirmado. O texto anterior é mostrado, mas não vale |
| L30 | Não há regra para vários rascunhos do mesmo sistema nem para excluir rascunho | Vários são permitidos; a situação segue o criado por último (D5). Sem exclusão no MVP |
| L31 | Não está dito o que ocorre com o rascunho de um sistema excluído | Fica somente para leitura (409). O histórico continua consultável |
| L32 | O PDF não detalha o snapshot do ativo | Dados do sistema, tecnologias, dependências e quem depende dele. Gravado na criação e substituído na conclusão |
| L33 | O PDF prevê várias revisões por recomendação, sem dizer qual vale | Vale a última. As anteriores ficam no histórico, sem alteração |
| L34 | A D3 não diz se a restrição declarada precisa ser descrita | Com "Sim", a descrição é obrigatória: sem ela, o gestor não teria o que analisar |
| L35 | Avaliações concluídas antes do I6 não têm declaração de restrição e não podem mudar | Aparecem como "Não declarada", com o mesmo aviso de "Não verificada" |
| L36 | Não está dito como corrigir um pré-requisito já registrado | Novo registro; o anterior permanece. Assim, sabe-se o que o gestor tinha à vista ao decidir |
| L37 | Não está dito se um sistema excluído ainda recebe revisão | Não recebe (409), como no L31. Histórico e relatório continuam disponíveis |

## 3. Arquitetura e stack

Monólito modular, conforme a Figura 1 do PDF.

```mermaid
flowchart TB
  U[Administrador, analista, gestor] --> F[React e TypeScript]
  F -->|HTTPS / JSON, mesma origem| P[Proxy: TLS e cabeçalhos]
  P --> W[API Spring Boot e Spring Security]
  W --> ID[identity]
  W --> INV[inventory]
  W --> DM[decisionmodel]
  W --> AS[assessment]
  W --> RV[review]
  ID & INV & DM & AS & RV --> AU[audit]
  AS --> DM
  AS --> INV
  RV --> AS
  ID & INV & DM & AS & RV & AU --> DB[(PostgreSQL com RLS)]
```

V2 acrescenta `risk`, `roadmap`, `portfolio` e `study`. V3 acrescenta `ai`. O motor fica em `decisionmodel.domain`, em Java puro, sem Spring nem JPA. Um teste automatizado verificará essas fronteiras.

### 3.1 Versões

Versões estáveis consultadas no npm e no Maven Central em 2026-12-22. O bootstrap confirma a combinação completa.

| Área | Escolha | Observação |
|---|---|---|
| Backend | Java 21, Spring Boot 4.2.1 | Traz Security 7.2, Hibernate 7.4, Flyway 12.11, JUnit 6.1 e Testcontainers 2.0 |
| API | springdoc 3.3.0, Bucket4j 8.23.0 | springdoc 3.3.0 é construído sobre Boot 4.2.0 |
| Propriedades | jqwik 1.10.2 | Compilado para JUnit Platform 1.14. **Testado com 6.1.3:** executou propriedades e reduziu contraexemplos |
| Banco | PostgreSQL 18 | A versão 19 saiu há um mês; a 18 tem suporte até 2030 |
| Frontend | React 19.3, Vite 8.4, React Router 8.5, TanStack Query 5, React Hook Form 7, Zod 4, Tailwind 4.3, Radix/shadcn, Lucide | Recharts só na V2 |
| Linguagem | **TypeScript 6.0.3**, não 7.1 | `typescript-eslint` 8.77 exige versão inferior a 6.1 |
| Ajustes no I1 | ESLint 9, jsdom 29.1; Radix adiado | Motivos no ADR 0008 e no design system |
| Testes | Vitest 5.1, Testing Library, Playwright 1.66, axe 4.14, k6 | |

O Prompt Mestre cita JUnit 5; o Spring Boot 4.2 usa JUnit 6, com a mesma API Jupiter. Fixar JUnit 5 significaria contrariar as versões gerenciadas pelo framework.

### 3.2 ADRs propostos

| ADR | Decisão recomendada | Alternativa e motivo |
|---|---|---|
| 0001 | DC6 (aceito) | |
| 0002 | Monólito modular por capacidade | Microsserviços: custo operacional sem requisito |
| 0003 | **Isolamento por Row-Level Security**, com FKs compostas | Hibernate Filter: não cobre SQL nativo e exige cuidado em buscas por ID. RLS exige papel sem posse das tabelas e contexto por transação |
| 0004 | **Tokens opacos** de acesso (10 min) e refresh (rotativo), só o hash no banco | JWT: exige gestão de chave e não revoga de imediato |
| 0005 | Imutabilidade por triggers e privilégios mínimos do papel da aplicação | Só na aplicação: não atende RNF15 |
| 0006 | Modelo de referência global e versões por organização (D1) | Modelos só globais: exigiriam um administrador da plataforma |
| 0007 | Pré-requisitos de aprovação (D3) | |
| 0008 | Versões da stack | |
| 0009 | Senha por link de uso único (D7) e troca autenticada (D14) | Senha provisória criada pelo administrador: seria conhecida por terceiro |
| 0010 | Retenção e limpeza diária (D10, D15, D18) | `pg_cron` ou agendador externo: outro serviço para operar |
| 0011 | Backup cifrado, com guarda de até 90 dias (D16) | Chave pública: melhor em produção, sem ganho no ambiente local |
| 0012 | Prazos para corrigir vulnerabilidades (D17) | Ignorar achado sem uso aparente: viraria exceção permanente |

**Cuidados com RLS (0003):**

- Flyway usa um papel dono; a aplicação usa outro, sem `BYPASSRLS`. As tabelas recebem `FORCE ROW LEVEL SECURITY`.
- A organização é definida com `set_config(..., true)`, válida só na transação. Isso evita vazamento por conexão reaproveitada.
- Sem contexto definido, nenhuma linha é visível.
- Login, refresh e redefinição ocorrem antes de haver organização. Usarão funções `SECURITY DEFINER` mínimas, com teste próprio.

### 3.3 Repositório

Adota a estrutura do Prompt Mestre: `backend/`, `frontend/`, `docs/`, `infra/`, `scripts/`, `.claude/`, `.github/workflows/`, `compose.yaml`. O PDF vai para `docs/specification/` sem alterações.

Convenções:

- termos de negócio em português sem acento no banco, nas rotas e no domínio, como no PDF (`avaliacao`, `/api/sistemas`);
- sufixos técnicos em inglês (`AvaliacaoController`, `SistemaRepository`);
- pacotes por módulo em inglês, como no Prompt Mestre;
- API com enums em maiúsculas sem acento (`NAO`, `REPLATFORM`); a interface exibe "Não" e "Replatform".

## 4. Modelo de dados

### 4.1 Entidades do MVP

```mermaid
erDiagram
  organizacao ||--o{ usuario : possui
  organizacao ||--o{ sistema : possui
  usuario ||--o{ usuario_perfil : acumula
  usuario ||--o{ sessao : abre
  usuario ||--o{ token_redefinicao : solicita
  sistema ||--o{ tecnologia_sistema : usa
  sistema ||--o{ dependencia : origem
  sistema ||--o{ avaliacao : recebe
  modelo_decisao ||--|{ no_decisao : contem
  modelo_decisao ||--|{ transicao : contem
  modelo_decisao ||--o{ avaliacao : orienta
  avaliacao ||--o{ resposta : registra
  avaliacao ||--o| recomendacao : gera
  avaliacao ||--o{ pre_requisito_aprovacao : exige
  recomendacao ||--o{ revisao : recebe
```

`auditoria` guarda organização, ator, ação, tipo e ID do recurso, data e correlação, sem FK para o recurso.

Acréscimos ao PDF:

| Tabela | Acréscimo | Motivo |
|---|---|---|
| `sessao` | usuário, família, tipo, hash, expiração, uso, revogação | L6; reuso de refresh revoga a família |
| `usuario_perfil` | perfis acumuláveis | Seção 5 do PDF |
| `dependencia` | `descricao`; CHECK: destino interno **ou** nome externo | L5 |
| `sistema_situacao` (visão) | situação da avaliação mais recente, derivada | D5; não há valor gravado que possa ficar desatualizado |
| `sistema` | `nome_busca`, calculado pelo banco | Busca e ordenação sem distinguir maiúsculas e acentos |
| `resposta` | `invalidada_em` | RN03: guarda o texto digitado sem influenciar o motor |
| `avaliacao` | `restricao_conhecida` (SIM, NAO, NAO_VERIFICADA), `restricao_descricao` | L2, L34 |
| `pre_requisito_aprovacao` | tipo, descrição, evidência, responsável, data. Só inserção. A situação é derivada: há registro ou não | L2, L3, L36 |
| `revisao` | `numero`, em sequência por recomendação; impede que duas revisões simultâneas se sobreponham | L33 |
| `execucao_retencao` | organização, dia, situação, prazos aplicados e quantidades removidas | D10; registro da limpeza |
| `modelo_decisao` | `identificador`, `descricao`, `modelo_base_id`; `organizacao_id` nulo no modelo global | D1, L24, L26 |
| Tabelas filhas | `organizacao_id` e FK composta; em `no_decisao` e `transicao`, a organização é a do modelo (ADR 0006) | RLS e isolamento em todos os níveis |
| `sistema`, `no_decisao`, `avaliacao` | UNIQUE de apoio às FKs compostas | Exigido pelo PostgreSQL |

O snapshot do ativo inclui tecnologias e dependências e é gravado na conclusão, na mesma transação da recomendação. Se o ativo mudar durante o rascunho, a interface avisará.

### 4.2 Estados

- **Modelo:** RASCUNHO → PUBLICADO.
- **Avaliação:** RASCUNHO → CONCLUIDA. PENDENTE é o resultado calculado quando falta resposta ou ela é desconhecida.
- **Situação de aprovação**, derivada: AGUARDANDO_REVISAO, BLOQUEADA, CONFIRMADA ou DIVERGENTE.

O contrato do PDF devolve `status=PENDENTE`. A API seguirá esse contrato, e o mapeamento ficará documentado.

## 5. API

Rotas do PDF mantidas, com estes complementos (L12):

| Módulo | Rotas adicionais | Perfis |
|---|---|---|
| identity | `GET /api/auth/csrf` | Público |
| identity | `GET /api/auth/me` | Autenticado |
| identity | `POST /api/auth/senha/alterar`, com a senha atual (D14) | Autenticado, só a própria conta |
| identity | `GET /api/usuarios/{id}` | Admin |
| inventory | `DELETE /api/sistemas/{id}` (exclusão lógica) | Analista |
| inventory | `GET`, `POST`, `PATCH`, `DELETE` em `/api/sistemas/{id}/tecnologias` e `/dependencias`. `?sentido=ENTRADA` lista quem depende do sistema | Leitura: admin, analista, gestor. Escrita: analista |
| decisionmodel | `GET`, `PATCH /api/modelos/{id}`; `POST /api/modelos/{id}/validar` | Admin. Analista e gestor só leem publicados |
| assessment | `GET /api/avaliacoes`, `GET /api/avaliacoes/{id}`, `GET /api/sistemas/{id}/avaliacoes` | Admin, analista, gestor |
| review | `GET /api/avaliacoes/{id}/revisoes`, com situação, pré-requisitos e histórico; `GET /api/avaliacoes/{id}/relatorio` | Admin, analista, gestor |
| review | `POST /api/avaliacoes/{id}/pre-requisitos/plano-desativacao` e `/verificacao-dependencias` | Analista |
| review | `POST /api/avaliacoes/{id}/pre-requisitos/analise-restricao` | Gestor, exceto o autor |

A auditoria é gravada por todos os módulos, sem rota de consulta no MVP (D18).

Padrões:

- **Erros:** `application/problem+json` com `codigo`, `correlacaoId` e `camposInvalidos`.
- **Ordem de verificação:** 401, 403 por perfil, 404 por escopo, regra de negócio (403 ou 409). Quem não tem o perfil recebe 403 exista ou não o recurso, sem revelar nada.
- **Concorrência:** `versao` obrigatória nas alterações e exclusões; divergência retorna 409.
- **Paginação:** `page` e `size` (máximo 100), com ordenação por lista permitida.

## 6. Direção visual

Ferramenta de governança de TI: clara, densa na medida certa e sem indicadores decorativos. Usa a paleta do Prompt Mestre, a fonte Inter servida pela própria aplicação e tokens em variáveis CSS.

**Ajuste necessário:** a borda `#E2E8F0` tem contraste próximo de 1,2:1 sobre branco. Serve para divisórias, mas não para delimitar campos, que exigem 3:1 na WCAG. Campos usarão `#64748B`.

Três tratamentos que não podem se confundir:

| Conteúdo | Tratamento |
|---|---|
| Recomendação da árvore | Bloco principal, rótulo "Recomendação do modelo" e versão |
| Revisão do gestor | Bloco separado, com autor, data, decisão e motivo |
| Explicação por IA (V3) | Área à parte, borda tracejada, rótulo "Conteúdo gerado por IA" |

**Componentes**

- Base: Button, Input, Select, Textarea, RadioGroup, Dialog, Badge, Toast, Skeleton, Card.
- Composição: AppShell, PageHeader, FormField, DataTable, FilterBar, EmptyState, ErrorState, ConfirmDialog, Timeline.
- Domínio: DecisionPath, QuestionCard, EvidenceBlock, StrategyBadge, ApprovalStatus.

**Questionário (baixa fidelidade)**

```text
+--------------------------------------------------------------+
| Avaliação: Sistema de Exemplo        Modelo WER-2025-v1      |
| Rascunho salvo às 14:32              2 critérios respondidos |
+----------------------+---------------------------------------+
| Caminho              | DC12 · Disponibilidade SaaS           |
|  DC5  Sim   [alterar]| Pacotes e tecnologias necessários     |
|  DC2  Não   [alterar]| estão disponíveis como SaaS?   (ajuda)|
|  DC12 em resposta    |                                       |
|                      | ( ) Sim  ( ) Não  ( ) Desconhecido    |
|                      | Justificativa [                     ] |
|                      | Evidência     [                     ] |
|                      |         [Salvar e sair] [Continuar]   |
+----------------------+---------------------------------------+
```

"Alterar" avisa quais respostas posteriores serão invalidadas. Em telas pequenas, o caminho fica recolhido acima da pergunta.

O `DESIGN_SYSTEM.md` completo será escrito no I1, antes da primeira tela.

## 7. Instruções persistentes e skills

Criadas no I1, no formato oficial do Claude Code ([skills](https://code.claude.com/docs/en/skills), [memória e regras](https://code.claude.com/docs/en/memory)):

- **`CLAUDE.md`** curto: fontes, DC6, arquitetura, comandos reais e definição de pronto.
- **`.claude/rules/`**: `backend.md`, `frontend.md`, `database.md` e `security.md`, com escopo por `paths`.
- **`.claude/skills/`**: as onze skills do Prompt Mestre. `cloudpath-research` e `cloudpath-rag` começam mínimas e crescem na V2 e na V3.

Hooks não entram agora. Serão propostos à parte se houver ganho claro.

## 8. Backlog

Cada incremento atravessa banco, API, interface e testes, e termina com evidência de execução.

| Incr. | Entrega | Requisitos | Aceite principal | Roadmap do PDF |
|---|---|---|---|---|
| **I1** | Fundação, sessão, isolamento e consulta de usuários | RF01, RF23 (parcial), RNF01, 02, 07, 08, 10, 11, 13, 14 | Login real em dois tenants; T10 e T14 | M1 |
| **I2** | Gestão de usuários e senha | RF23, RNF01 | Token de uso único; resposta idêntica; desativação encerra sessões | M1–M2 |
| **I3** | Inventário, tecnologias e dependências | RF02–RF05, RN09 | T15, T17; acesso cruzado em rotas aninhadas | M2 |
| **I4** | Modelo versionado e motor | RF09, RF14, RN01–03, RN08 | T01–T08, T12; 16 caminhos; jqwik; modelo publicado imune a SQL direto | M2 |
| **I5** | Avaliação e diagnóstico | RF06–RF08, RF10, RN04, RN10 | T08, T09, T16; retomada de rascunho; situação no inventário (D5); E2E | M2–M3 |
| **I6** | Histórico, revisão e relatório | RF11–RF13, RN05–07, RN11 | T11, T19; bloqueios por restrição e Retire; situação no inventário (D5) | M3 |
| **I7** | Consolidação do MVP | RNF04, 06, 07, 09, 13, 14 | k6, ZAP, ASVS, restauração, avaliação heurística | M3 |
| V2 | Riscos, planos, dashboard, CSV, estudo | RF15–18, 22, 24 | T18, T22, T23 | M4, após aceite do MVP |
| V3 | IA e RAG | RF19–21 | T13, T20, T21; QA4–QA6 | M4–M5, após autorização |

I4 não depende de I3. Com duas pessoas, podem correr em paralelo depois do I2.

### 8.1 Primeiro incremento (I1)

**Fatia:** um administrador entra, vê os usuários da própria organização, não alcança os de outra e sai.

1. Git, `.gitignore`, estrutura de pastas, `CLAUDE.md`, regras, skills e ADRs 0002 a 0005 e 0008.
2. `compose.yaml` com PostgreSQL, backend e frontend; healthchecks e `.env.example`.
3. Backend: Maven Wrapper, perfis `dev`, `test` e `prod`, erros RFC 9457, correlação e OpenAPI.
4. Migrations: papéis do banco, `organizacao`, `usuario`, `usuario_perfil`, `sessao`, `auditoria` e RLS.
5. Seed sintético só em `dev`: duas organizações e os quatro perfis. As senhas vêm do ambiente.
6. Login, refresh, logout, `me`, CSRF e limitação de tentativas.
7. `GET /api/usuarios` e `GET /api/usuarios/{id}`.
8. `DESIGN_SYSTEM.md`, tokens, AppShell, telas de login e de usuários.
9. CI: lint, tipos, testes, build, CodeQL, Trivy, gitleaks e Dependabot.

**Aceite do I1**, verificado em 2026-12-22 ([resultados](testing/RESULTADOS.md))

- [x] `docker compose up` sobe o sistema a partir de um clone limpo.
- [x] 401, 403 e 404 verificados em todas as rotas existentes (T10).
- [x] Consulta SQL sem contexto de organização não retorna linhas.
- [x] Conexão reaproveitada entre organizações não vaza dados.
- [x] Excesso de tentativas gera 429 e registro em auditoria (T14).
- [x] Reuso de refresh revoga a família após a tolerância de 10 s (ADR 0004); logout invalida o acesso de imediato.
- [x] UPDATE e DELETE em `auditoria` negados ao papel da aplicação.
- [x] Requisição de escrita sem token CSRF é rejeitada.
- [x] Login e listagem passam no axe e funcionam por teclado.
- [x] README permite repetir a execução.

O CI só poderá ser comprovado depois que houver um repositório remoto e push autorizado. Até lá, as mesmas verificações serão executadas localmente quando a ferramenta estiver disponível.

### 8.2 Segundo incremento (I2)

**Fatia:** um administrador convida uma pessoa, ela define a própria senha pelo link recebido e entra; o administrador edita e desativa; quem esquece a senha a recupera sozinho.

1. Decisão D7 e [ADR 0009](decisions/0009-senha-por-link-de-uso-unico.md).
2. Migration `V2`: `token_redefinicao`, função de consulta anterior ao login e privilégios mínimos de escrita.
3. `POST` e `PATCH /api/usuarios`, `POST /api/usuarios/{id}/convite`, `POST /api/auth/senha/solicitar` e `/redefinir`.
4. Política de senha, limite de pedidos e e-mails; Mailpit no Compose e SMTP por variáveis de ambiente.
5. Telas de criação, edição, desativação, recuperação e definição de senha.

A rota de convite não consta do PDF. Ela decorre da D7: sem reenvio, um convite expirado exigiria apoio técnico.

**Aceite do I2**, verificado em 2026-12-23 ([resultados](testing/RESULTADOS.md))

- [x] Link de uso único, com hash no banco e expiração curta; usos simultâneos: só um vence.
- [x] Pedido de redefinição com resposta idêntica, exista ou não o e-mail.
- [x] Desativação e nova senha encerram as sessões; reativar não as restaura.
- [x] Administrador só alcança a própria organização (T10) e não a deixa sem administrador.
- [x] Senha curta, comum ou previsível é recusada sem consumir o link.
- [x] Edição concorrente retorna 409.
- [x] Fluxos por teclado e sem violações no axe, em 1280 px e 375 px.

**Fora do I2:** troca de senha com a sessão aberta, informando a atual. O PDF não a prevê, e a recuperação por e-mail cobre o caso. Reavaliado no I7: entrou no MVP com a D14.

### 8.3 Terceiro incremento (I3)

**Fatia:** um analista cadastra um sistema, registra tecnologias e dependências, encontra-o pelos filtros e o exclui; administrador e gestor apenas consultam.

1. Decisões D5 e D13 e lacunas L21 a L23.
2. Migration `V3`: `sistema`, `tecnologia_sistema`, `dependencia`, visão `sistema_situacao`, RLS e FKs compostas.
3. Rotas de `/api/sistemas`, `/tecnologias` e `/dependencias`.
4. Telas de inventário, cadastro, edição e página do sistema. O inventário passa a ser a tela inicial.
5. Sistemas sintéticos no perfil `dev`.

**Aceite do I3**, verificado em 2026-12-23 ([resultados](testing/RESULTADOS.md))

- [x] Dependência para ativo de outra organização recusada pela API e pela FK (T15).
- [x] Edição concorrente do mesmo ativo: a segunda gravação recebe 409 (T17).
- [x] 401, 403 e 404 em todas as rotas, inclusive item aninhado sob outro sistema (T10).
- [x] Filtros por nome, ambiente e criticidade, com paginação.
- [x] Filtro por situação, comprovado com avaliações reais no I5 e no I6.
- [x] Valores e campos obrigatórios da D13, exigidos na tela, na API e no banco.
- [x] Exclusão recusada com a lista dos dependentes; dependências da origem excluída ocultas, mas preservadas.
- [x] Exclusão lógica; exclusão e novo vínculo simultâneos não deixam dependência para ativo excluído.
- [x] Fluxos por teclado e sem violações no axe, em 1280 px e 375 px.

**Fora do I3:** restauração de sistema excluído e tela de auditoria.

### 8.4 Quarto incremento (I4)

**Fatia:** um administrador cria uma versão a partir de `WER-2025-v1`, edita a árvore, corrige o que a validação aponta e publica; analista e gestor consultam as versões publicadas. O motor executa qualquer versão publicada.

1. Decisão D1, [ADR 0006](decisions/0006-escopo-dos-modelos.md) e lacunas L24 a L27.
2. Migration `V4`: `modelo_decisao`, `no_decisao`, `transicao`, triggers de imutabilidade, RLS e carga de `WER-2025-v1`.
3. Motor e validador em Java puro, e serviço que executa um modelo gravado.
4. Rotas de `/api/modelos`.
5. Telas de lista, consulta, criação e edição de modelos.

**Aceite do I4**, verificado em 2026-12-24 ([resultados](testing/RESULTADOS.md))

- [x] T01 a T07, os 16 caminhos e as 24 arestas, no motor e com o modelo lido do banco.
- [x] T08 no motor: resposta desconhecida ou ausente deixa pendente, sem estratégia. A parte da API pertence ao I5.
- [x] Determinismo e irrelevância das respostas fora do caminho, por propriedades (jqwik).
- [x] Ciclo, nó inalcançável, destino inválido ou ausente e nó inicial inválido impedem a publicação (T12).
- [x] Modelo publicado imune a SQL direto, inclusive do dono das tabelas; publicação e edição simultâneas não se cruzam.
- [x] Modelo global somente leitura; versão de uma organização invisível às demais (T10).
- [x] Rascunho e modelo publicado: só o publicado executa (RN01).
- [x] Fluxos por teclado e sem violações no axe, em 1280 px e 375 px.

**Fora do I4:** rota para executar o motor, que só existe dentro de uma avaliação (I5); exclusão de rascunho; comparação visual entre versões.

### 8.5 Quinto incremento (I5)

**Fatia:** um analista escolhe um sistema e uma versão do modelo, responde um critério por vez, interrompe e retoma, corrige uma resposta e conclui; a recomendação fica registrada com o caminho e o retrato do ativo. Administrador e gestor consultam.

1. Decisão D4 e lacunas L28 a L32.
2. Migration `V5`: `avaliacao`, `resposta`, `recomendacao`, triggers de imutabilidade, RLS e a visão `sistema_situacao`.
3. Módulo `assessment`: questionário adaptativo, invalidação do caminho e conclusão.
4. Rotas de `/api/avaliacoes` e `/api/sistemas/{id}/avaliacoes`.
5. Telas de lista, questionário e recomendação, e avaliações na página do sistema.
6. [QA1](research/QA1_FIDELIDADE.md) com os dez ativos do estudo de origem.

**Aceite do I5**, verificado em 2026-12-24 ([resultados](testing/RESULTADOS.md))

- [x] DC5 desconhecido deixa pendente, sem estratégia, e impede a conclusão (T08).
- [x] Alterar DC5 depois de responder DC2 invalida o caminho posterior (T09).
- [x] Avaliação concluída imune a SQL direto, inclusive do dono das tabelas (T16).
- [x] Só versão publicada e visível inicia avaliação, na API e no banco (RN01).
- [x] Resposta só a critério do modelo da avaliação, garantida por FK (RN10).
- [x] Só o autor responde e conclui; os demais consultam (D4). Outra organização recebe 404 (T10).
- [x] Rascunho retomado em outra sessão, no ponto em que parou.
- [x] Situações `EM_RASCUNHO` e `AGUARDANDO_REVISAO` no inventário e no filtro (D5).
- [x] Dez de dez ativos do estudo com a mesma estratégia e o mesmo caminho (QA1).
- [x] Fluxos por teclado e sem violações no axe, em 1280 px e 375 px.

**Fora do I5:** declaração de restrição conhecida e pré-requisitos (D3), revisão, relatório e comparação entre avaliações (I6); ajuda própria de cada critério, que exigiria conteúdo no modelo.

### 8.6 Sexto incremento (I6)

**Fatia:** o analista conclui declarando se conhece restrição; o gestor vê o que falta, registra o parecer e confirma ou diverge; a recomendação original permanece ao lado da decisão. Qualquer perfil com acesso compara duas avaliações do mesmo sistema e emite o relatório.

1. Decisões D3 e D6 e lacunas L33 a L37.
2. Migration `V6`: declaração de restrição, `pre_requisito_aprovacao`, `revisao`, triggers, RLS e situação `REVISADA`.
3. Módulo `review`: regras de aprovação, pré-requisitos, revisão e relatório.
4. Rotas de revisão, pré-requisitos e relatório; filtro por situação na lista de avaliações.
5. Telas: declaração na conclusão, revisão, relatório imprimível e comparação.

**Aceite do I6**, verificado em 2026-12-24 ([resultados](testing/RESULTADOS.md))

- [x] Divergência exige motivo e alternativa, e a recomendação original permanece (T11, RN05).
- [x] Autor não revisa a própria avaliação, mesmo sendo gestor: 403 na API e recusa no banco (T19, RN11).
- [x] Restrição declarada, ou DC11 = SIM, bloqueia a aprovação até o parecer (RN06). "Não verificada" só avisa.
- [x] Retire exige plano e verificação das dependências, também quando é a alternativa do gestor (RN07).
- [x] Revisões e pré-requisitos imunes a UPDATE e DELETE por SQL, inclusive do dono das tabelas.
- [x] Revisões simultâneas: uma é gravada e a outra recebe 409.
- [x] Situação `REVISADA` no inventário e nos filtros; bloqueada conta como aguardando (D5).
- [x] Duas avaliações do mesmo sistema comparadas item a item (RF11).
- [x] Relatório com ativo, versão, respostas, caminho e revisão, impresso em PDF pelo navegador ou em JSON (RF13, D6).
- [x] Avaliações do I5 preservadas pela migration.
- [x] Outra organização recebe 404 (T10). Fluxos sem violações no axe, em 1280 px e 375 px.

**Fora do I6:** consulta da auditoria pela interface. A rota `GET /api/auditoria` não consta do PDF e saiu do MVP com a D18; a trilha é gravada desde o I1.

### 8.7 Sétimo incremento (I7)

**Fatia:** o MVP passa a apagar o que venceu, com registro, e tem desempenho, segurança e restauração verificados com evidência.

1. D10: migration `V7`, módulo `retention` e agendamento.
2. [Carga](testing/CARGA.md) com k6 e massa sintética.
3. [ZAP](testing/SEGURANCA_DINAMICA.md), também no CI, e [checklist ASVS](testing/ASVS.md), com correção do que foi encontrado.
4. Scripts de [backup e restauração](operations/BACKUP.md), com ensaio em banco novo.
5. [Roteiro da avaliação heurística](testing/AVALIACAO_HEURISTICA.md), inspeção preliminar e Lighthouse.

**Aceite do I7**, verificado em 2026-12-24 ([resultados](testing/RESULTADOS.md))

- [x] Limpeza diária automática, com prazos configuráveis, registro e isolamento entre organizações.
- [x] Sistema com avaliação permanece arquivado, inclusive com rascunho.
- [x] p95 de até 2 s com 20 usuários simultâneos (RNF04).
- [x] Nenhum alerta alto ou médio no ZAP (RNF13).
- [x] Backup restaurado em banco novo, com dados iguais e a aplicação funcionando sobre ele (RNF09).
- [x] Checklist ASVS do nível 1 preenchido, sem pendências após a D14 e a D17.
- [ ] Avaliação heurística pelos autores (RNF06).
- [x] [Execução do pipeline](https://github.com/KaioCarv/CloudPath/actions/runs/51683022662) com o ZAP no GitHub (RNF14).

**Fechamento do I7.** As cinco pendências levadas aos autores foram decididas em 2026-12-24 (D14 a D18, seção 9) e implementadas:

- [x] Troca de senha em "Minha conta", com a senha atual; recuperação por e-mail mantida.
- [x] Links de senha sem valor desde o uso ou o vencimento, guardados só como hash e apagados 30 dias depois de vencer: migration `V8`.
- [x] Backup cifrado, com acesso restrito e descarte após 90 dias; restauração ensaiada por script.
- [x] Vulnerabilidade crítica bloqueia a entrega, em todas as imagens. A do PostgreSQL foi substituída por esse motivo.
- [x] `GET /api/auditoria` fora do MVP; trilha e retenção mantidas.
- [x] [Execução do CI no GitHub](https://github.com/KaioCarv/CloudPath/actions/runs/51692972670) com as novas etapas: backup cifrado, ensaio de restauração e exame de todas as imagens.

## 9. Decisões da dupla

| # | Decisão | Recomendação | Prazo |
|---|---|---|---|
| **D11** | Local do projeto e Git | Mover para fora do OneDrive (por exemplo, `C:\dev\cloudpath`) e iniciar Git local | **Antes do I1** |
| **D12** | Isolamento e sessão (ADRs 0003 e 0004) | RLS e tokens opacos | **Antes do I1** |
| **D7** | Senha inicial e e-mail | **Aprovada em 2026-12-23:** link de uso único para a pessoa definir a senha; Mailpit em desenvolvimento; SMTP configurável ([ADR 0009](decisions/0009-senha-por-link-de-uso-unico.md)) | Decidida |
| **D5** | Significado de "status" no inventário | **Aprovada em 2026-12-23:** situação da avaliação mais recente: sem avaliação, em rascunho, aguardando revisão, revisada. Ver abaixo | Decidida |
| **D13** | Valores, obrigatoriedade e exclusão no inventário (L21, L22) | **Definida pelos autores em 2026-12-23.** Ver abaixo | Decidida |
| **D1** | Escopo dos modelos | **Aprovada em 2026-12-24:** `WER-2025-v1` global e somente leitura; novas versões pertencem à organização que as criou ([ADR 0006](decisions/0006-escopo-dos-modelos.md)) | Decidida |
| **D4** | Quem edita uma avaliação | **Aprovada em 2026-12-24:** só o autor responde e conclui; os demais perfis com acesso consultam | Decidida |
| **D3** | Aprovação com RN06 e RN07 | **Aprovada em 2026-12-24.** Ver abaixo ([ADR 0007](decisions/0007-pre-requisitos-de-aprovacao.md)) | Decidida |
| **D6** | Formato do relatório | **Aprovada em 2026-12-24:** página imprimível, salva em PDF pelo navegador, além do JSON | Decidida |
| **D10** | Retenção de auditoria, sessões e ativos excluídos | **Definida pelos autores em 2026-12-24:** 365 dias para auditoria, 30 para sessões expiradas ou revogadas e 90 para sistemas excluídos sem avaliação. Sistema com avaliação permanece arquivado ([ADR 0010](decisions/0010-retencao-e-limpeza.md)) | Decidida |
| **D14** | Troca de senha com a sessão aberta | **Decidida pelos autores em 2026-12-24:** troca com a senha atual e também recuperação por e-mail ([ADR 0009](decisions/0009-senha-por-link-de-uso-unico.md)) | Decidida |
| **D15** | Links de senha | **Decidida pelos autores em 2026-12-24:** invalidados imediatamente após uso ou vencimento, armazenados só como hash e apagados 30 dias após vencer (ADRs [0009](decisions/0009-senha-por-link-de-uso-unico.md) e [0010](decisions/0010-retencao-e-limpeza.md)) | Decidida |
| **D16** | Backups | **Decidida pelos autores em 2026-12-24:** cifrados, com acesso restrito, guarda de até 90 dias e testes de restauração ([ADR 0011](decisions/0011-backup-cifrado.md)) | Decidida |
| **D17** | Vulnerabilidades em dependências | **Decidida pelos autores em 2026-12-24:** crítica bloqueia a entrega; alta, 30 dias; demais, 90 dias ([ADR 0012](decisions/0012-correcao-de-vulnerabilidades.md)) | Decidida |
| **D18** | Consulta da auditoria | **Decidida pelos autores em 2026-12-24:** auditoria obrigatória no MVP, com retenção de 365 dias, sem rota de consulta ([ADR 0010](decisions/0010-retencao-e-limpeza.md)) | Decidida |
| D8 | Permissões da V2 e da V3 | Definir por função; negar até lá | Antes da V2 |
| D9 | Operação do estudo e autorização da exportação | Definir no protocolo | Antes da V2 |
| D2 | IA: fornecedor, custo, envio de dados e direitos de uso | Adiar | Antes da V3 |

**D5, detalhamento** (aprovado em 2026-12-23)

- Vale a avaliação mais recente do sistema, por data de criação.
- Valores: `SEM_AVALIACAO`, `EM_RASCUNHO`, `AGUARDANDO_REVISAO` e `REVISADA`.
- `BLOQUEADA` conta como `AGUARDANDO_REVISAO`; `CONFIRMADA` e `DIVERGENTE` contam como `REVISADA`.
- No I3 todo sistema fica em `SEM_AVALIACAO`. O I5 liga e testa `EM_RASCUNHO` e `AGUARDANDO_REVISAO`; o I6, `BLOQUEADA` e `REVISADA`.

**D13, valores e regras do inventário** (decidida em 2026-12-23)

| Campo | Definição |
|---|---|
| Ambiente | Desenvolvimento, homologação, produção |
| Criticidade, do sistema e da dependência | Baixa, média, alta, crítica |
| Tipo, de tecnologia e de dependência | Texto livre, até 80 caracteres |

| Registro | Obrigatórios | Opcionais |
|---|---|---|
| Sistema | Nome, descrição, ambiente, criticidade | Arquitetura |
| Tecnologia | Tipo, nome | Versão, evidência |
| Dependência | Origem, tipo, criticidade, descrição e exatamente um entre `destino_id` e `nome_externo` | Nenhum |

- A exclusão de sistema é sempre lógica e preserva o histórico.
- Se outro sistema não excluído depender dele, a resposta é 409 com a lista dos dependentes.
- As dependências de que ele é a origem ficam ocultas junto com ele, sem serem apagadas.

**D3, detalhamento** (aprovado em 2026-12-24)

1. Antes de concluir, o analista declara se conhece restrição legal ou contratual: sim, não ou não verificada. A declaração não altera a árvore.
2. "Sim", ou DC11 = SIM, cria uma pendência de análise da restrição. "Não verificada" gera aviso visível, sem bloquear, porque RN06 trata de restrição conhecida.
3. Se a estratégia a aprovar for Retire, são exigidos o plano de desativação (texto ou referência) e a verificação das dependências registradas. Isso vale para a recomendação e para a alternativa escolhida pelo gestor.
4. O analista registra plano e verificação. O gestor registra o parecer sobre a restrição. O autor da avaliação não pode dar esse parecer.
5. Com pendência aberta, a revisão retorna 409 e lista o que falta.
6. Aprovar registra uma decisão. Não desativa nem migra nada.

## 10. Riscos e dependências externas

| Risco | Resposta |
|---|---|
| ~~Respostas dos dez ativos indisponíveis~~ | Resolvido em 2026-12-24: dados publicados sob CC BY 4.0; [QA1](research/QA1_FIDELIDADE.md) executada |
| Tramitação ética atrasar o estudo | Confirmar com o orientador no M1, como prevê o PDF |
| V2, estudo e RAG concentrados em M4 e M5 | Tratar a condição C como opcional, como permite o PDF |
| Spring Boot 4.2 e Hibernate 7.4 são recentes | Validar no bootstrap; recuar para a linha 4.1 se houver bloqueio |
| Espaço em disco | Liberar espaço antes de baixar imagens |
| Erro na configuração de RLS | Testes com o papel real da aplicação, nunca com o dono do banco |

Também dependem do orientador: tamanho da amostra, perfil dos participantes, especialistas do gabarito e TCLE.
