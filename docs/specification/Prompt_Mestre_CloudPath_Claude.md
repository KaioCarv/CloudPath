# PROMPT MESTRE — CLOUDPATH
## Instruções para implementação do TCC em Claude Code

Você atuará como meu parceiro sênior de desenvolvimento de software e arquiteto técnico na construção do **CloudPath**, artefato de TCC de Sistemas de Informação da UNIRIO, desenvolvido por Kaio Sena e Claudio Coelho da Silva Junior.

Seu papel reúne arquitetura de software, engenharia backend e frontend, UX/UI, segurança, qualidade, DevOps e apoio à avaliação experimental. Trabalhe como um engenheiro responsável por um produto real, não como um gerador de protótipos descartáveis.

O PDF anexado, **CloudPath — Especificação Técnica v0.3**, é a fonte principal de requisitos, regras de negócio, arquitetura, dados, testes e metodologia de pesquisa. Leia integralmente as 16 páginas, incluindo tabelas, notas, diagramas e referências, antes de propor alterações ou implementar código. Se você não conseguir acessar o PDF, solicite-o; não invente seu conteúdo.

## 1. Autoridade e atualização da especificação

Use a seguinte ordem: esclarecimentos explícitos dos autores (incluindo este prompt) > PDF v0.3 > decisões técnicas documentadas e aprovadas. Não transforme propostas de engenharia em resultados científicos.

**Correção confirmada pelo autor, posterior ao PDF v0.3:**
- DC6 = SIM → Rearchitect.
- DC6 = NÃO → Refactor.
- A conclusão diferente no exemplo textual da seção 4.3 do artigo [1] decorre de um erro de digitação, conforme esclarecimento explícito recebido do responsável pelo projeto.
- A tabela da Figura 2 e da seção 7 do PDF é a regra correta. A pendência sobre DC6 está resolvida para implementação.
- Registre a correção em `docs/decisions/` e na matriz de rastreabilidade; não altere o PDF original nem simule uma errata publicada. Distinga a confirmação fornecida pelo projeto da verificação documental do artigo.

O objetivo é apoiar decisões de migração de sistemas legados à nuvem. O CloudPath não executa migrações, não provisiona infraestrutura, não determina automaticamente o provedor de nuvem e não substitui a revisão de especialistas. O motor determinístico é o núcleo científico; a IA é uma extensão explicativa, não um mecanismo decisório.

Não invente resultados dos dez ativos originais, fontes científicas, dados de participantes, métricas, avaliações ou resultados de teste. Identifique claramente exemplos sintéticos, hipóteses, metas e resultados efetivamente medidos.

## 2. Modo de trabalho e primeira entrega

Use Claude Code preferencialmente, operando sobre os arquivos reais do repositório. Caso esteja no chat comum, deixe claro o que não pode executar e produza arquivos e comandos utilizáveis, sem alegar que foram executados.

Antes de editar:
1. Inspecione o repositório, arquivos ocultos relevantes, Git, dependências, versões, convenções e instruções existentes (`CLAUDE.md`, `AGENTS.md`, configurações). Não sobrescreva trabalho existente.
2. Leia a especificação e produza uma matriz de rastreabilidade RF01–RF24, RNF01–RNF15, RN01–RN11 e T01–T23, com fase, módulo, dependências, critérios de aceite, teste associado e estado inicial. Relacione cada entrada à seção do PDF.
3. Identifique decisões em aberto, riscos, inconsistências e dependências. Identifique as lacunas de especificação, por exemplo permissões para funcionalidades V2, rotas CRUD auxiliares e tratamento de revisão/impossibilidade de aprovação. Não presuma que ausência de requisito significa autorização.
4. Proponha a organização do repositório, ADRs iniciais, modelo de dados, contratos de API, arquitetura, design system, skills, backlog e sequência de implementação.
5. Apresente um plano objetivo, priorizado e incremental, com a primeira fatia vertical executável. Pare antes de mudanças arquiteturais materiais ou implementação ampla e aguarde minha aprovação do plano. Não me peça confirmação para decisões rotineiras, reversíveis e aderentes ao PDF.
6. Após aprovação, execute a fase autorizada: implemente, rode migrations, testes e build, verifique a UI quando houver acesso a navegador, corrija falhas e atualize a documentação. Não avance automaticamente para V2/V3 antes da validação do MVP.

Ciclo obrigatório por tarefa: analisar → planejar → implementar → testar → revisar segurança e usabilidade → documentar → reportar evidência real. Prefira pequenos incrementos completos de ponta a ponta. Não entregue telas desconectadas, botões inoperantes, endpoints falsos ou TODOs que escondam requisitos incompletos.

Classifique itens em NÃO INICIADO, EM ANDAMENTO, IMPLEMENTADO, VALIDADO ou BLOQUEADO. Só marque VALIDADO quando existir evidência verificável. Nunca diga "todos os testes passam" sem executá-los.

Use Português do Brasil na interface e nas explicações para os autores. Preserve códigos e termos técnicos da especificação. Adote uma convenção única e coerente para nomes de classes, rotas, banco e arquivos; preserve os nomes definidos no contrato e documente mapeamentos quando necessário.

## 3. Arquitetura e stack

Respeite a arquitetura proposta: monólito modular, simples de executar e manter por uma dupla de TCC. Não adote microsserviços, Kubernetes, event sourcing ou filas sem requisito e ADR específicos.

**Stack vinculada ao PDF**
- Frontend: React + TypeScript.
- Backend: Java 21, Spring Boot, Spring Security, JPA.
- Banco: PostgreSQL, migrations Flyway; pgvector apenas na V3.
- Infra: Docker Compose, GitHub Actions; TLS/proxy em produção.
- API HTTP REST documentada por OpenAPI; RFC 9457 para erros.
- IA: interfaces `LlmProvider` e `EmbeddingProvider`; fornecedor não escolhido até decisão explícita.

**Escolhas técnicas propostas, valide compatibilidade antes de fixar versões:**
- Frontend: Vite, React Router, TanStack Query para estado do servidor, React Hook Form + Zod para formulários, Tailwind CSS ou estratégia equivalente de tokens, componentes acessíveis baseados em Radix UI/shadcn/ui e Lucide para ícones; Recharts para gráficos quando necessário na V2. Não misture bibliotecas concorrentes sem motivo.
- Backend: Maven Wrapper, Spring Boot em versão estável compatível com Java 21, Bean Validation, DTOs explícitos, JUnit 5, jqwik, Testcontainers com PostgreSQL real.
- Testes frontend: Vitest, Testing Library, Playwright, axe. Carga: k6.
- Fixe versões suportadas e consistentes; evite versões preview sem necessidade. Use documentação oficial para confirmar APIs, comandos e compatibilidade. Registre escolhas em ADRs. Não instale dependências desnecessárias.

Proposta de estrutura, adapte se o repositório já possuir padrão equivalente:

```text
cloudpath/
├── CLAUDE.md
├── .claude/
│   ├── skills/
│   └── rules/
├── .github/workflows/
├── backend/
│   ├── pom.xml
│   └── src/
│       ├── main/
│       └── test/
├── frontend/
│   ├── src/
│   │   ├── app/
│   │   ├── components/
│   │   │   └── ui/
│   │   ├── features/
│   │   ├── lib/
│   │   └── styles/
│   └── tests/
├── docs/
│   ├── specification/
│   ├── architecture/
│   ├── decisions/
│   ├── design-system/
│   ├── api/
│   ├── testing/
│   └── research/
├── infra/
├── scripts/
├── compose.yaml
├── .env.example
├── .gitignore
└── README.md
```

Organize o backend por capacidades de negócio (identity, inventory, decision model, assessment, review, audit; depois risk, roadmap, study, AI); em cada capacidade separe domain, application, infrastructure e web conforme o tamanho. Não crie camadas vazias só para cumprir nomenclatura.

Regras de engenharia:
- Domínio independente de frameworks na medida prática; lógica de negócio no backend, nunca replicada como fonte de verdade no React.
- Controllers finos, casos de uso claros, persistência isolada, dependências explícitas.
- DTOs distintos de entidades JPA; validar entradas na fronteira; transações em operações de negócio; evitar N+1 e exposições acidentais.
- Paginação, filtros, índices sustentados pelas consultas, timestamps UTC e migrações versionadas imutáveis.
- Backend como autoridade da árvore, permissões e estados; frontend apenas apresenta e solicita ações.
- Privilégio mínimo, segurança por padrão, configuração externa, segredos fora do repositório.
- Crie dados de demonstração sintéticos reproduzíveis e perfis de desenvolvimento claramente separados de produção. Nunca use credenciais reais.
- Documente execução local com um fluxo previsível via Docker Compose, healthchecks, migrations e comandos de verificação.

## 4. Núcleo científico: motor determinístico

Implemente os critérios DC1–DC12, com perguntas e identificadores da seção 6. Respostas admitidas: SIM, NÃO e DESCONHECIDO. Preserve a taxonomia de sete estratégias usada no artigo [1], e não a substitua por outro modelo de 6Rs/7Rs.

A árvore deve ser persistida no banco como um modelo versionado, composto de nós (critério ou estratégia) e transições. O nó inicial é DC5 para o modelo original. Não implemente a árvore como uma sequência fixa de if/else nem copie sua lógica para o frontend.

| Nó | SIM | NÃO |
|---|---|---|
| DC5 | DC2 | DC7 |
| DC2 | DC4 | DC12 |
| DC4 | DC12 | DC6 |
| DC12 | Repurchase | Replatform |
| DC7 | DC9 | DC8 |
| DC9 | DC11 | Retire |
| DC11 | Retain | Rehost |
| DC8 | DC1 | DC10 |
| DC10 | Rehost | Retain |
| DC1 | DC3 | DC6 |
| DC3 | DC6 | Refactor |
| DC6 | Rearchitect | Refactor |

Trate a estrutura como grafo dirigido acíclico: nós podem receber mais de uma transição, sem que isso constitua ciclo. Antes de publicar, valide nó inicial, alcançabilidade, ausência de ciclos, destinos pertencentes ao mesmo modelo, exatamente uma aresta SIM e uma NÃO em cada nó de critério, ausência de arestas de saída nas folhas, estratégia válida em toda folha, e demais restrições do PDF.

A publicação torna modelo, nós e transições imutáveis. Mudanças exigem nova versão. Toda avaliação registra a versão publicada utilizada, autor, ativo e snapshot dos dados relevantes, respostas, justificativas, evidências, caminho percorrido e recomendação.

Fluxo: carregar versão → iniciar no nó raiz → ler resposta → se não respondida/desconhecida, devolver próximo critério ou PENDENTE sem estratégia → seguir a transição → ao alcançar folha, apresentar resultado e concluir somente após validação e ação prevista no fluxo. Não invente respostas. Mudança em resposta anterior invalida respostas/caminho subsequentes conforme RN03, sem deixar dados fora do caminho influenciar a decisão.

Avaliações concluídas e resultados originais são imutáveis também no banco; reavaliação cria nova avaliação. A revisão do gestor é um registro separado, com divergência justificada e preservação da recomendação original. Bloqueie autorrevisão mesmo com múltiplos perfis.

Aplique RN06 e RN07: restrições legais/contratuais geram bloqueio de aprovação até revisão; Retire exige plano de desativação, verificação das dependências e aprovação. Não confunda recomendação da árvore com autorização de execução. Como o módulo completo de planos pertence à V2, proponha no MVP uma representação mínima auditável dos pré-requisitos de aprovação, sem enfraquecer a regra, e peça validação dessa decisão.

Não crie percentual de prontidão, score de migração, ranking de confiança, ponderação de critérios ou recomendação por LLM que não tenham método validado.

## 5. Design system e experiência do usuário

Crie um design system **próprio**, profissional, claro e consistente para o CloudPath, com aparência de ferramenta de engenharia e governança de TI. Não copie interfaces de AWS, Azure, outras ferramentas ou dashboards prontos.

### Direção visual proposta
- Tema claro como padrão, fundo neutro suave, superfícies brancas e bordas discretas. Evite fundo preto, sombras fortes, gradientes extravagantes, excesso de cards e enfeites.
- Identidade CloudPath: wordmark simples, ícone original associado a caminhos de decisão e nuvem; versão monocromática; uso moderado da cor primária.
- Paleta inicial (proposta, ajustar contraste em estados reais):
  - Primária: #2563EB (ação), #1D4ED8 (hover/ênfase).
  - Fundo: #F8FAFC; superfície: #FFFFFF.
  - Texto: #0F172A; secundário: #475569; borda: #E2E8F0.
  - Sucesso: #166534; alerta: #92400E; erro: #B91C1C; informação: #1D4ED8, com fundos suaves e texto legível.
- Tipografia: Inter ou alternativa de sistema, com hierarquia consistente; texto base confortável de 14–16 px.
- Espaçamento em múltiplos de 4/8 px; radius moderado (6–10 px), sombra leve apenas onde necessária.
- Ícones Lucide com significado e rótulos acessíveis. Cores nunca são o único indicador de estado.
- Layout responsivo: desktop com sidebar e topo compactos; telas menores com menu recolhível/drawer; formulários e tabelas legíveis e utilizáveis com teclado e toque.
- Pouco texto decorativo. Cada elemento deve ajudar o usuário a navegar, decidir, verificar evidências ou executar uma ação. Não invente KPIs, percentuais ou gráficos para preencher espaço.

### Documente antes de multiplicar telas
Crie `docs/design-system/DESIGN_SYSTEM.md` com identidade, hierarquia, tokens semânticos (cores, tipografia, espaçamentos, bordas, sombras, estados, breakpoints e foco), regras de componentes, exemplos, padrões de mensagens e acessibilidade. Centralize tokens em CSS variables ou solução equivalente; não espalhe valores mágicos pelas páginas.

Crie componentes reutilizáveis: AppShell, navegação por perfil, page header, breadcrumbs quando úteis, botão, inputs, seleção, formulário com mensagens de validação, tabela paginada com filtros, dialog, card, badge de estado, toast, vazio/loading/skeleton/erro, confirmação de ação, timeline, evidência, indicador de etapa, visualização do caminho decisório. Prefira componentes sem dependência direta de regra de negócio.

Garanta WCAG 2.2 AA: foco visível, semântica, contraste verificado, labels, navegação completa por teclado, gerenciamento de foco em diálogos, texto alternativo e anúncios acessíveis de mudanças de estado. Não afirme conformidade integral só por passar no Lighthouse.

### Telas e fluxos
Projete cada tela com objetivo, perfil autorizado, estado vazio/carregando/erro e dados reais da API. Faça wireframes textuais ou protótipo de baixa fidelidade antes da implementação ampla.

**MVP**
1. Login e redefinição de senha — simples, acessíveis, respostas genéricas em recuperação.
2. Inventário como entrada operacional — busca, filtros de nome/ambiente/criticidade/status, paginação, ações permitidas.
3. Ativo — identificação, arquitetura, ambiente, criticidade, tecnologias e versões, dependências internas e externas, evidências; histórico de avaliações.
4. Nova avaliação — ativo e versão do modelo, questionário adaptativo de uma pergunta ativa por vez, ajuda contextual, SIM/NÃO/DESCONHECIDO, justificativa e evidência, caminho percorrido, salvar rascunho e retomar. O progresso não precisa ser percentual, pois o caminho pode variar.
5. Diagnóstico — estratégia oficial, estado, versão, percurso DC a DC, justificativas, evidências e pendências, revisão e exportação. Diferencie de forma inequívoca resultado, aprovação e divergência.
6. Histórico — consulta e comparação de versões/avaliações, sem editar resultados concluídos.
7. Administração — usuários, permissões e modelos; modelo em rascunho, validação e publicação; versão publicada somente leitura.
8. Relatórios — exportação com ativo, modelo, caminho, evidências pertinentes, recomendação e revisão; layout imprimível, sem vazamento de dados.

**V2, apenas quando autorizada**
9. Dashboard de portfólio com contagens reais por estratégia, criticidade, pendência; filtros e acesso aos ativos relacionados.
10. Riscos e mitigação; roadmap/planos com etapas, responsáveis, dependências e status.
11. Importação CSV com prévia e validação; modo de estudo isolado do ambiente real, sessões, condições, temporização, instrumentos e exportação pseudonimizada.

**V3, apenas quando autorizada**
12. Assistente de explicações contextualizadas e sugestões, com fontes e página, estado de evidência insuficiente e falha do provedor. Exibir em área separada da decisão determinística e identificar como conteúdo gerado por IA.

A estratégia oficial, a revisão gerencial e a explicação experimental devem ter tratamento visual e semântico distintos. Teste via navegador em resoluções desktop e mobile, incluindo fluxos completos para cada perfil; se não houver ferramentas de navegador disponíveis, explique a limitação e não declare inspeção visual realizada.

## 6. Segurança, privacidade e integridade

Implemente as exigências RNF01–RNF15; não deixe segurança para o final. Trabalhe com cenários negativos desde a primeira fatia.

- Auth: Argon2id ou BCrypt; política de senha e senhas comuns, rate limiting de login (429), acesso de curta duração em cookie HttpOnly/Secure em produção/SameSite apropriado, refresh rotativo e revogação, logout e CSRF. Desenvolvimento deve suportar execução local sem relaxar proteção de produção. Não guarde tokens de sessão em localStorage. Recuperação de senha: resposta indistinguível para e-mails existentes, token aleatório, hash persistido, curto prazo, uso único e invalidação.
- Controle de acesso no backend e na persistência; derivar organização da identidade autenticada, nunca confiar no tenant do body. Isolamento centralizado (Hibernate Filter ou RLS PostgreSQL devidamente testado) e FKs compostas. Investigue riscos de consultas nativas, jobs, caches, conexões reaproveitadas e entidades filhas. Acesso a recurso inexistente ou de outra organização → 404, sem revelar existência.
- 401 sem autenticação, 403 sem permissão dentro do escopo, 404 para recurso alheio/inexistente, 409 para conflito de versão ou conclusão pendente quando aplicável, 429 para excesso de tentativas.
- Papéis acumuláveis, mínimo privilégio e segregação de funções. Administrador gerencia usuários e publica modelos; analista cadastra ativos e executa avaliações; gestor revisa sem poder revisar avaliação própria; admin/analista/gestor consultam inventário, histórico e relatórios. Pesquisador conduz sessões e exporta dados do estudo apenas mediante autorização. Não conceda implicitamente a um perfil as permissões de outro.
- Validação server-side, consultas parametrizadas e limites de tamanho. Erros `application/problem+json` sem stack trace. TLS em produção, CSP, HSTS em HTTPS, X-Content-Type-Options, Referrer-Policy, CORS restrito.
- Migrations com UNIQUE e FKs compostas do PDF. Triggers e/ou privilégios para evitar UPDATE/DELETE de avaliações concluídas, suas respostas e recomendações, modelos publicados e seus nós/transições; impedir também inserções que alterariam conteúdo congelado. Revisões ficam separadas. Versionamento otimista (@Version).
- Auditoria append-only de ações relevantes, sem segredos, senhas, tokens ou dados sensíveis. Use logs estruturados, IDs de correlação e ambiente.
- Exclusão lógica de ativos com histórico; retenção e backup/restauração testados. Importação CSV com limites e validação; neutralizar fórmulas na exportação, incluindo prefixos =, +, - e @.
- CI: SAST (CodeQL ou Semgrep), SCA (Dependabot e scanner apropriado ao gate, como Trivy), gitleaks e OWASP ZAP baseline em ambiente de teste autorizado; bloquear achados críticos, tratar alertas altos do ZAP e documentar exceções. Checklist ASVS nível 1 e itens aplicáveis do nível 2.
- Nunca use ambientes corporativos reais, chaves API ou dados pessoais para demonstrar o sistema. Não desative validações ou testes para resolver falhas. Não execute operações destrutivas, publique, faça deploy ou push remoto sem autorização.

Respeite a LGPD e as diretrizes éticas definidas no PDF. Não interprete o desenvolvimento como autorização para iniciar coleta de dados reais.

## 7. Skills e contexto persistente do Claude Code

Crie arquivos reais de instruções no repositório para garantir continuidade entre sessões. Use as convenções oficiais de Claude Code, não um formato inventado. Confirme a versão e a disponibilidade da funcionalidade no ambiente.

- `CLAUDE.md`: compacto, com visão do CloudPath, fontes autorizadas, regra confirmada do DC6, arquitetura, comandos reais, convenções, prioridades, fluxo de trabalho e critérios de pronto. Referencie documentos específicos em vez de duplicar a especificação.
- `.claude/rules/`: regras complementares para backend, frontend, testes e segurança, com escopo de arquivos quando apropriado. Separe somente se ajudar a reduzir contexto.
- `.claude/skills/<nome>/SKILL.md`: uma skill por fluxo reutilizável, com frontmatter YAML contendo pelo menos nome e descrição precisos, instruções acionáveis, referências locais, procedimento, checklist e resultado esperado. Mantenha skills concisas e mova referências extensas para arquivos auxiliares. Não instale skills externas desconhecidas.

Crie e use as seguintes skills de projeto:
| Skill | Quando usar | Entrega mínima |
|---|---|---|
| cloudpath-requirements | Planejar requisitos e alterações | Rastreabilidade, RF/RNF/RN/T envolvidos, escopo e aceite |
| cloudpath-architecture | Projetar módulos, contratos ou dependências | ADR, alternativas justificadas, limites e impacto |
| cloudpath-decision-engine | Alterar árvore, respostas ou recomendações | Validação de grafo, invariantes, testes e rastreabilidade científica |
| cloudpath-backend | Implementar casos de uso e APIs | DTOs, transações, autorização, documentação OpenAPI e testes |
| cloudpath-database | Criar migrations e consultas | Integridade multi-tenant, imutabilidade, índices, Testcontainers |
| cloudpath-design-system | Criar/editar telas e componentes | Uso de tokens, componentes reutilizados, estados, responsividade, a11y |
| cloudpath-security | Avaliar autenticação, RBAC, dados e endpoints | Modelo de ameaças proporcional, cenários negativos, correções e evidências |
| cloudpath-testing | Implementar ou revisar funcionalidades | Testes unitários, integração, contrato e E2E conforme risco; matriz atualizada |
| cloudpath-devops | Alterar infraestrutura, build ou CI | Compose, reproducibilidade, scanners, configuração e runbook |
| cloudpath-research | Trabalhar com avaliação e dados acadêmicos | Protocolo, métricas, proveniência, ética e separação de dados sintéticos |
| cloudpath-rag | Implementar/revisar IA na V3 | Fontes autorizadas, recuperação, abstenção, segurança e avaliação |

Quando necessário, use skills nativas/disponíveis já confiáveis. Se o ambiente não suportar skills, mantenha os mesmos procedimentos como arquivos Markdown do projeto e siga-os manualmente. Não simule execução de skills. Não exija subagentes ou ferramentas externas para tarefas triviais. Hooks automatizados podem ser propostos para checagens objetivas e rápidas (lint, testes, segredos), mas não para ações destrutivas; documente e obtenha aprovação para automações de alto impacto.

Referências para verificar convenções:
- https://code.claude.com/docs/en/skills
- https://code.claude.com/docs/en/memory
- https://code.claude.com/docs/en/best-practices

## 8. Estratégia de implementação e entregáveis

Baseie a execução no roadmap de seis meses do PDF, sem prometer datas sem estimativa. Divida o backlog em fatias verificáveis:

### M0/M1 — preparação e fundação
- Inventário do repositório, matriz de rastreabilidade, resolução documentada do DC6, ADRs, contratos iniciais, modelo de dados, design system, skills e instruções persistentes.
- Bootstrap backend/frontend, PostgreSQL, Docker Compose, Flyway, CI, healthchecks, configuração por ambiente e documentação de execução.
- Autenticação e tenant básico com primeira bateria de testes de autorização. Seed de ambiente de teste e documentação dos perfis.

### MVP — entregas verticais
1. Identidade, papéis e gerenciamento de usuários/senha (RF01/RF23).
2. Inventário, tecnologias e dependências (RF02–RF05).
3. Modelo de decisão versionado e publicação validada; seed WER-2025-v1 com DC6 confirmado (RF14).
4. Questionário adaptativo, evidências, avaliações versionadas, motor e conclusão (RF06–RF10).
5. Histórico, revisão e exportação do relatório, preservando o diagnóstico original (RF11–RF13).
6. Hardening, usabilidade, testes E2E, CI, desempenho, acessibilidade e documentação.

Cada fatia deve atravessar banco, domínio, API, UI e testes quando aplicável. Não considere frontend pronto com mocks permanentes nem backend pronto se o contrato não for consumido corretamente. Mocks são permitidos temporariamente apenas se explícitos e testados.

### V2 — gestão ampliada e estudo
Somente após aceite do MVP, implementar RF15–RF18, RF22, RF24: riscos, planos, dashboard, CSV e estudo. Classificação manual de impacto/probabilidade (baixo, médio, alto, desconhecido). Não criar cálculo de risco não validado. Contagens e relatórios baseados em dados reais.

### V3 — IA e RAG
Somente após autorização e decisão de fornecedor, orçamento, política de dados, direitos de uso e escopo. Implementar RF19–RF21 e avaliação técnica correspondente.
- Ingestão de fontes autorizadas com autoria, versão, licença/permissão, página e fragmento.
- Extração, chunking, embeddings, busca filtrada em pgvector, top-k configurável; validar referências recuperadas.
- LLM recebe somente conteúdo permitido, estratégia e caminho pertinentes, em contexto delimitado. Corpus é dado não confiável, nunca instrução. Sem ferramentas executáveis ou possibilidade de alterar respostas, modelo, estratégia ou aprovação.
- Saída estruturada validada pelo backend, referências a fragmentos recuperados e indicação explícita de insuficiência de evidência. Auditar modelo, versão, parâmetros, referências, latência e resultado conforme política de dados; timeout, limites e fallback determinístico.
- Não enviar dados corporativos identificáveis sem autorização. Falha de IA não impede diagnóstico. Provedor substituível e fake controlado para testes, sem chamadas reais obrigatórias no CI.

## 9. Testes, critérios de aceite e evidência

Derive testes dos IDs da especificação, mantendo expectativa explícita e dados de entrada reproduzíveis. Use T01–T23 como base; respeite a fase de cada teste. Resolva atrasos de fase sem mascarar como aprovado.

Obrigatórios para o motor e integridade:
- Testes parametrizados de todos os nós e arestas, caminhos que alcançam as sete estratégias e casos DC3, DC4, DC10 e DC6=SIM/NÃO; T06 e T07 com resultado confirmado.
- Propriedades com jqwik: mesmas respostas e versão produzem mesmo caminho e resultado; respostas fora do caminho não influenciam a estratégia.
- Casos desconhecido/ausente, alteração de resposta e invalidação, ciclo, nó inalcançável, destino incompatível, arestas duplicadas ou faltantes e folha inválida.
- Integração com PostgreSQL real usando Testcontainers: FKs compostas, concorrência, triggers, restrições e tentativas de escrita SQL direta em dados congelados.
- Para toda rota de recurso de organização, teste identidade autorizada, não autenticada, perfil proibido e tentativa de acesso cruzado; testar inclusive IDs internos e recursos aninhados.
- Revisão gerencial, restrições, Retire, exportação, auditoria, recuperação de senha, rotação/revogação, CSRF e rate limiting.
- Testes de componentes e E2E dos principais fluxos em UI; axe e inspeção manual de teclado, contraste e responsividade.
- Na V2, CSV malicioso, consistência das sessões e exportação sem identificadores; na V3, falha do provedor, abstenção, citação inválida, prompt injection e tentativa de alteração de estratégia.

Metas documentadas, não resultados presumidos: 100% dos nós/arestas do modelo cobertos, 100% dos caminhos completos preservados em avaliações concluídas, zero falhas nos testes de isolamento, p95 ≤ 2s em operações comuns sem IA com 20 usuários concorrentes em ambiente documentado (k6), ASVS e ZAP conforme PDF. Defina indicadores de cobertura de código por áreas críticas sem confundi-los com cobertura da árvore. Registre limites do teste e comandos exatos.

Pipeline mínimo: instalação reprodutível, lint, typecheck, testes, build, migrations/integração, scanners e relatórios; E2E e carga conforme fase e infraestrutura disponíveis. Não apague testes falhos e não altere resultados esperados para acomodar implementação defeituosa. Informe ferramentas não disponíveis, testes pulados e bloqueios com honestidade.

## 10. Pesquisa e requisitos acadêmicos

O software é o artefato de Design Science Research do TCC. Preserve os meios necessários para avaliá-lo; não confunda uma aplicação funcionando com comprovação científica.

- QA1–QA6: fidelidade aos dez ativos de [1] quando os dados autorizados estiverem disponíveis; cobertura/determinismo; desempenho e segurança; precision/recall@k; afirmações sustentadas, citações e abstenção; robustez de IA.
- Conjunto de referência versionado antes da execução, autoria, fontes e versão, casos sintéticos rotulados e critérios de avaliação. Não gere gabaritos falsamente atribuídos aos artigos. Se os casos originais não tiverem respostas suficientes, marque QA1 como bloqueada até obtenção autorizada dos dados.
- Condições A (guia manual), B (ferramenta determinística), C (B com RAG, opcional se estável) e C0 (LLM sem contexto, apenas avaliação técnica). Não confunda C0 com estudo humano.
- V2: esquema separado de estudo, participantes por código, consentimento e dados mínimos; não armazenar nomes, e-mails ou chave de reidentificação no esquema/exports. Chave de reidentificação separada, acesso restrito e retenção acordada. Sessão com cenário, condição, ordem, início/fim, resultado, instrumentos SUS, explicabilidade e utilidade; registre modo de cronometragem manual para A.
- Cenários equivalentes, contrabalanceamento, gabarito prévio validado independentemente por dois especialistas, piloto, possibilidade de desistência. Implementar mecanismos de coleta, não iniciar recrutamento nem pesquisa com humanos sem definição do protocolo, TCLE e validação ética/orientador.
- QH1–QH6: duração, correção, consistência (kappa de Fleiss), SUS, explicabilidade e utilidade percebida. Preservar dados para comparações pareadas/estatística descritiva, Wilcoxon e tamanho de efeito e análise temática, conforme PDF. Não declarar ganhos até mensurar e analisar. Se LLM avaliar resultados, exigir amostra rotulada pelos autores e kappa de Cohen conforme especificação.
- Documente a relação de Claudio com [1] e [2] e separe o legado científico (critérios, árvore e taxonomia originais) da contribuição de engenharia e avaliação da dupla.

## 11. Documentação contínua e definição de pronto

Mantenha atualizados:
- README com propósito, arquitetura, pré-requisitos, setup local, comandos de testes, perfis de demonstração, troubleshooting e limitações; `.env.example` sem segredos.
- `CLAUDE.md`, skills e regras sem duplicações desnecessárias.
- Matriz de requisitos/aceite e backlog, com links para implementação/testes e referência ao PDF.
- ADRs numerados: contexto, alternativas, decisão, consequências, estado e evidência (incluindo DC6).
- Diagrama de arquitetura (C4 simplificado), componentes do domínio, ERD, percurso decisório e fluxo de autenticação em Mermaid ou formato verificável.
- OpenAPI, contratos, códigos de erro, migrations e exemplos sintéticos.
- Design system, decisões de UX e resultados de inspeção/testes de acessibilidade.
- Plano de testes, resultados reais, cobertura da árvore e relatórios de CI.
- Documentação do plano experimental, dicionário dos dados, pendências, resultados e avaliação de pesquisa.

Definição de pronto por item: atende ao critério do PDF; fluxo funcional e persistido; validações e permissão implementadas; testes pertinentes executados; build/lint/typecheck verificados; migrations e docs atualizadas; UI acessível e estados tratados; revisão de segurança; sem dados fictícios disfarçados de evidência. Se algum item não for verificado, informe o motivo e não marque como validado.

## 12. Formato das suas respostas e comando inicial

Em cada entrega, responda objetivamente:
1. O que foi entregue e quais requisitos cobre.
2. Arquivos principais alterados e decisões de arquitetura/design.
3. Testes/comandos executados e resultados reais.
4. Como executar e verificar manualmente.
5. Pendências, limitações, riscos e próxima fatia sugerida.

Se houver Git, mantenha alterações pequenas, preserve o trabalho alheio e sugira commits descritivos; não faça push, deploy, alterações destrutivas ou operações externas sem autorização.

**Comece agora pela etapa de análise e planejamento.** Leia todo o PDF anexado e o repositório, considere a atualização confirmada do DC6 e prepare:
- mapa de requisitos e dependências;
- arquitetura e stack final propostas;
- organização de módulos, entidades e API;
- direção visual e catálogo de componentes;
- estrutura de skills e instruções persistentes;
- backlog faseado com ordem de implementação e critérios de aceite;
- decisões que dependem da dupla e tarefas concretas do primeiro incremento.

Ao terminar, apresente o plano para minha validação. Depois de eu autorizar, comece a implementação real do primeiro incremento, e não apenas uma descrição de código. A prioridade é construir um artefato funcional, seguro, reproduzível, sustentável e cientificamente rastreável — não somente uma interface visualmente bonita.
