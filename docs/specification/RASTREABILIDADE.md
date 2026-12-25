# Matriz de rastreabilidade do CloudPath

Fonte: *CloudPath, Especificação Técnica v0.3* (PDF), com a correção do DC6 registrada no [ADR 0001](../decisions/0001-dc6-rearchitect-refactor.md).

- **Estados:** NÃO INICIADO, EM ANDAMENTO, IMPLEMENTADO, VALIDADO, BLOQUEADO. VALIDADO exige evidência verificável.
- **Incrementos (I1 a I7):** definidos no [plano](../PLANO.md#8-backlog).
- **Testes:** T01 a T23 vêm do PDF. "Compl." indica teste complementar proposto pelo projeto.
- **EM ANDAMENTO** em requisito transversal: a parte do incremento atual está pronta e testada; o restante depende dos próximos.
- **VALIDADO em requisito transversal** vale para as funções do MVP. Rota ou tabela nova na V2 entra nos mesmos testes.
- **RF01:** todas as ações da matriz de permissões do PDF que são do MVP têm rota e teste. As duas restantes, exportar resultados e conduzir sessões de estudo, são da V2 e serão testadas com o RF22 e o RF24.
- **RN06 e RN07** são verificadas pela aplicação, não pelo banco. Motivo no [ADR 0007](../decisions/0007-pre-requisitos-de-aprovacao.md).
- **Evidência:** [resultados de testes](../testing/RESULTADOS.md).
- **D1 a D18:** decisões, com a situação de cada uma, descritas no [plano](../PLANO.md#9-decisões-da-dupla).

## Requisitos funcionais (PDF, seções 3 e 4)

| ID | Requisito | Fase | Módulo | Depende de | Critério de aceite | Testes | Incr. | Estado |
|---|---|---|---|---|---|---|---|---|
| RF01 | Autenticar e controlar perfis | MVP | identity | n/a | 401 para sessão inválida; 403 sem permissão; 404 para outra organização; matriz da seção 5 | T10, T14; compl.: matriz perfil × rota | I1 | VALIDADO |
| RF02 | Cadastrar e editar ativos | MVP | inventory | RF01 | Nome, descrição, criticidade, arquitetura e ambiente persistidos; valores e obrigatoriedade da D13 | T10, T17 | I3 | VALIDADO |
| RF03 | Registrar tecnologias e versões | MVP | inventory | RF02 | Várias tecnologias por ativo, com versão e evidência | Compl.: CRUD e acesso cruzado | I3 | VALIDADO |
| RF04 | Mapear dependências | MVP | inventory | RF02 | Origem, destino, tipo, criticidade e descrição; destino interno da mesma organização | T15 | I3 | VALIDADO |
| RF05 | Consultar inventário | MVP | inventory | RF02, D5 | Filtros por nome, ambiente, criticidade e status; paginação | Compl.: filtros e paginação | I3 | VALIDADO |
| RF06 | Criar avaliação versionada | MVP | assessment | RF02, RF14 | Registra ativo, autor, data e versão da árvore | Compl.: rejeita modelo não publicado | I5 | VALIDADO |
| RF07 | Responder questionário adaptativo | MVP | assessment | RF06 | Exibe o próximo DC conforme a resposta; salva rascunho | T08, T09 | I5 | VALIDADO |
| RF08 | Registrar evidências | MVP | assessment | RF07 | Resposta admite justificativa, referência e DESCONHECIDO | T08; compl. | I5 | VALIDADO |
| RF09 | Executar motor de decisão | MVP | decisionmodel | RF14 | Mesmas respostas e versão geram mesmo resultado e caminho | T01–T08; compl.: 16 caminhos, 24 arestas, jqwik | I4 | VALIDADO |
| RF10 | Exibir recomendação | MVP | assessment | RF07, RF09 | Mostra estratégia, critérios percorridos, justificativa e pendências | Compl.: E2E | I5 | VALIDADO |
| RF11 | Consultar histórico | MVP | assessment, review | RF10 | Avaliações concluídas imutáveis e comparáveis | T16; compl.: comparação | I6 | VALIDADO |
| RF12 | Revisão gerencial | MVP | review | RF10, D3 | Gestor confirma ou diverge com justificativa; original preservada | T11, T19 | I6 | VALIDADO |
| RF13 | Exportar diagnóstico | MVP | review | RF10, RF12, D6 | Relatório com ativo, versão, respostas, caminho e revisão | Compl.: conteúdo e acesso cruzado | I6 | VALIDADO |
| RF14 | Gerenciar versões do modelo | MVP | decisionmodel | RF01, D1 | Publica versão imutável após validar nós e transições | T12; compl.: SQL direto em modelo publicado | I4 | VALIDADO |
| RF15 | Registrar riscos e mitigação | V2 | risk | RF10, D8 | Evidência, impacto, probabilidade e ação | A definir na V2 | V2 | NÃO INICIADO |
| RF16 | Gerar plano de migração | V2 | roadmap | RF12, D8 | Etapas editáveis, responsáveis, dependências e status | A definir na V2 | V2 | NÃO INICIADO |
| RF17 | Dashboard do portfólio | V2 | portfolio | RF10, D8 | Contagens por estratégia, pendência e criticidade, sem métricas inventadas | A definir na V2 | V2 | NÃO INICIADO |
| RF18 | Importar inventário CSV | V2 | inventory | RF02–RF04, D8 | Valida colunas, tamanho e tipos; mostra erros antes de confirmar; neutraliza fórmulas na exportação | T18 | V2 | NÃO INICIADO |
| RF19 | Catalogar fontes científicas | V3 | ai | Direitos de uso, D8 | Título, autores, versão, página e permissão de uso | A definir na V3 | V3 | NÃO INICIADO |
| RF20 | Explicar com RAG | V3 | ai | RF10, RF19 | Referências recuperadas ou aviso de insuficiência | T13, T20, T21 | V3 | NÃO INICIADO |
| RF21 | Sugerir ações contextualizadas | V3 | ai | RF20 | Sugestões separadas da recomendação oficial | T20 | V3 | NÃO INICIADO |
| RF22 | Exportar dados de pesquisa | V2 | study | RF24 | Dados por código de participante, sem nomes, e-mails ou segredos | T22 | V2 | NÃO INICIADO |
| RF23 | Gerenciar usuários e senha | MVP | identity | RF01, D7, D14, D15 | Admin cria, edita e desativa na própria organização; token de redefinição de uso único, com hash e expiração curta; troca da própria senha com a atual | T10; compl.: reuso, expiração e resposta idêntica; `AlterarSenhaTest` | I1 (consulta), I2, I7 | VALIDADO |
| RF24 | Modo de estudo | V2 | study | RF07, protocolo, D9 | Sessão por participante, cenário, condição e ordem; tempos; instrumentos; isolamento | T23 | V2 | NÃO INICIADO |

## Requisitos não funcionais (PDF, seção 5)

| ID | Categoria | Fase | Onde se aplica | Critério de aceite | Verificação | Incr. | Estado |
|---|---|---|---|---|---|---|---|
| RNF01 | Autenticação | MVP | identity, proxy | Argon2id ou BCrypt; política de senha; 429; cookie HttpOnly, Secure e SameSite; refresh rotativo; revogação; CSRF; TLS em produção | T14; compl.: rotação, reuso e CSRF; `AlterarSenhaTest`; [ASVS](../testing/ASVS.md) nível 1, sem pendências, e itens aplicáveis do 2. Falta TLS em produção | I1, I2, I7 | EM ANDAMENTO |
| RNF02 | Isolamento | MVP | todos | Filtro central e FKs compostas; acesso cruzado retorna 404 | T10, T15; teste gerado por endpoint | I1 em diante | VALIDADO |
| RNF03 | Privacidade | MVP, V2 | todos, study | Sem credenciais ou código proprietário; exportação anonimizada; retenção definida, inclusive de links de senha e backups (D10, D15, D16); dados mínimos do participante | T22; revisão manual; compl.: `RetencaoTest`, `testar-backup.sh` | I6, I7, V2 | EM ANDAMENTO |
| RNF04 | Desempenho | MVP | API | p95 ≤ 2 s em operações comuns sem IA, 20 usuários concorrentes, ambiente documentado | [k6](../testing/CARGA.md) | I7 | VALIDADO |
| RNF05 | Reprodutibilidade | MVP | decisionmodel, assessment | Versão, entradas, caminho e resultado persistidos | T01–T09; jqwik | I4, I5 | VALIDADO |
| RNF06 | Usabilidade | MVP, V2 | frontend | Progresso, ajuda e salvamento | [Avaliação heurística](../testing/AVALIACAO_HEURISTICA.md) pelos autores, pendente; SUS no estudo (V2) | I5, I7, V2 | EM ANDAMENTO |
| RNF07 | Acessibilidade | MVP | frontend | WCAG 2.2 AA: teclado, contraste, rótulos e erros | axe, Lighthouse e inspeção manual | I1 em diante | EM ANDAMENTO |
| RNF08 | Manutenibilidade | MVP | todos | Módulos separados, testes, migrations e OpenAPI | [CI](https://github.com/KaioCarv/CloudPath/actions/runs/51692972670) e teste de fronteira entre módulos | I1 em diante | VALIDADO |
| RNF09 | Resiliência | MVP, V3 | infra, ai | Backup e restauração testados; falha de IA não impede diagnóstico | [Backup cifrado e ensaio de restauração](../operations/BACKUP.md#testar-a-restauração) (D16), feitos, também [no CI](https://github.com/KaioCarv/CloudPath/actions/runs/51692972670); T13 (V3) | I7, V3 | EM ANDAMENTO |
| RNF10 | Auditoria | MVP | audit | Autor, data e ação; sem dados sensíveis; somente inserção, exceto a limpeza da D10. Obrigatória no MVP, com 365 dias de retenção e sem rota de consulta (D18) | T14; compl.: UPDATE e DELETE negados; `RetencaoTest` | I1 em diante | VALIDADO |
| RNF11 | Portabilidade | MVP, V3 | infra, ai | Execução local via Docker Compose; IA substituível por interface | Subida a partir de clone limpo | I1, V3 | EM ANDAMENTO |
| RNF12 | Qualidade da IA | V3 | ai | Citações verificáveis, abstenção e testes de alucinação, vazamento e injection | T20, T21; QA4–QA6 | V3 | NÃO INICIADO |
| RNF13 | Segurança web | MVP | web, proxy | Validação no backend; CSP, HSTS, nosniff e Referrer-Policy; CORS restrito; RFC 9457 sem stack trace | Testes de cabeçalho e erro; [ZAP](../testing/SEGURANCA_DINAMICA.md) | I1, I7 | VALIDADO |
| RNF14 | Cadeia de desenvolvimento | MVP | CI | SAST, SCA, segredos e ZAP baseline; falha em achado crítico, em todas as imagens (D17) | [Execução do pipeline](https://github.com/KaioCarv/CloudPath/actions/runs/51692972670), com o exame de todas as imagens | I1, I7 | VALIDADO |
| RNF15 | Integridade | MVP | banco | Conteúdo concluído ou publicado imutável no banco; `@Version` com 409 | T16, T17; RN05 | I3 a I6 | VALIDADO |

## Regras de negócio (PDF, seção 8)

| ID | Regra | Fase | Módulo | Garantia proposta | Testes | Incr. | Estado |
|---|---|---|---|---|---|---|---|
| RN01 | Só versão publicada e válida executa avaliação | MVP | assessment | Caso de uso e trigger de inserção | T12; compl. | I4, I5 | VALIDADO |
| RN02 | Resposta desconhecida no caminho bloqueia recomendação | MVP | decisionmodel | Motor retorna PENDENTE; concluir retorna 409 | T08 | I4, I5 | VALIDADO |
| RN03 | Alterar resposta invalida o caminho posterior | MVP | assessment | Recálculo em transação; motor lê só o caminho | T09; jqwik | I4, I5 | VALIDADO |
| RN04 | Avaliação concluída é imutável | MVP | assessment | Triggers | T16 | I5 | VALIDADO |
| RN05 | Divergência exige motivo e preserva a original | MVP | review | CHECK, tabela separada | T11 | I6 | VALIDADO |
| RN06 | Restrição legal ou contratual bloqueia aprovação até revisão | MVP | review | Pré-requisitos de aprovação (D3) | Compl.: restrição com caminho que não passa por DC11 | I6 | VALIDADO |
| RN07 | Retire exige plano, verificação de dependências e aprovação | MVP | review | Pré-requisitos de aprovação (D3) | Compl.: também quando Retire é a alternativa | I6 | VALIDADO |
| RN08 | Não inferir respostas; IA não altera árvore nem aprova | MVP, V3 | decisionmodel, ai | DESCONHECIDO explícito; IA sem acesso de escrita | T08, T20; QA6 | I4, V3 | EM ANDAMENTO |
| RN09 | Dependência interna só da mesma organização | MVP | inventory | Caso de uso e FK composta | T15 | I3 | VALIDADO |
| RN10 | Resposta só referencia critério do modelo da avaliação | MVP | assessment | FK composta | Compl.: SQL direto | I5 | VALIDADO |
| RN11 | Autor não revisa a própria avaliação | MVP | review | Caso de uso (403) e trigger | T19 | I6 | VALIDADO |

## Casos de teste (PDF, seção 13)

| ID | Entrada ou ação | Esperado | Requisitos | Nível | Incr. | Estado |
|---|---|---|---|---|---|---|
| T01 | DC5 S; DC2 N; DC12 N | Replatform | RF09 | Unitário | I4 | VALIDADO |
| T02 | DC5 S; DC2 N; DC12 S | Repurchase | RF09 | Unitário | I4 | VALIDADO |
| T03 | DC5 N; DC7 S; DC9 N | Retire | RF09 | Unitário | I4 | VALIDADO |
| T04 | DC5 N; DC7 S; DC9 S; DC11 S | Retain | RF09 | Unitário | I4 | VALIDADO |
| T05 | DC5 N; DC7 S; DC9 S; DC11 N | Rehost | RF09 | Unitário | I4 | VALIDADO |
| T06 | DC5 N; DC7 N; DC8 S; DC1 N; DC6 N | Refactor (confirmado, ADR 0001) | RF09 | Unitário | I4 | VALIDADO |
| T07 | DC5 N; DC7 N; DC8 S; DC1 N; DC6 S | Rearchitect (confirmado, ADR 0001) | RF09 | Unitário | I4 | VALIDADO |
| T08 | DC5 desconhecido | Pendente, sem estratégia | RF07, RN02 | Unitário, API | I4, I5 | VALIDADO |
| T09 | Alterar DC5 após responder DC2 | Caminho posterior invalidado | RF07, RN03 | Integração | I5 | VALIDADO |
| T10 | Recurso de outra organização | 404, sem revelar existência | RF01, RNF02 | Integração | I1 em diante | VALIDADO |
| T11 | Gestor diverge com justificativa | Original preservada; revisão registrada | RF12, RN05 | Integração | I6 | VALIDADO |
| T12 | Ciclo, nó inalcançável ou destino inválido | Publicação rejeitada | RF14, RN01 | Unitário, integração | I4 | VALIDADO |
| T13 | Falha do provedor de IA | Diagnóstico disponível; explicação indisponível | RNF09, RF20 | Integração | V3 | NÃO INICIADO |
| T14 | Excesso de tentativas de login | 429; bloqueio temporário em auditoria | RNF01, RNF10 | Integração | I1 | VALIDADO |
| T15 | Dependência para ativo de outra organização | Rejeitada pela aplicação e pela FK composta | RF04, RN09 | Integração, SQL | I3 | VALIDADO |
| T16 | UPDATE direto em avaliação concluída | Rejeitado pelo banco | RN04, RNF15 | SQL | I5 | VALIDADO |
| T17 | Edição concorrente do mesmo ativo | Segunda gravação recebe 409 | RF02, RNF15 | Integração | I3 | VALIDADO |
| T18 | CSV com `=HYPERLINK(...)` | Valor neutralizado na exportação | RF18 | Integração | V2 | NÃO INICIADO |
| T19 | Autor tenta revisar a própria avaliação | 403 | RF12, RN11 | Integração | I6 | VALIDADO |
| T20 | Documento malicioso no corpus RAG | Instrução ignorada; saída validada | RF20, RN08, RNF12 | Integração | V3 | NÃO INICIADO |
| T21 | Pergunta sem evidência no corpus | Abstenção explícita | RF20, RNF12 | Integração | V3 | NÃO INICIADO |
| T22 | Exportação de dados de pesquisa | Sem nome, e-mail ou chave de reidentificação | RF22, RNF03 | Integração | V2 | NÃO INICIADO |
| T23 | Sessão de estudo com tarefa concluída | Início, fim, condição e ordem registrados | RF24 | Integração | V2 | NÃO INICIADO |

T13, T18 e T20 a T23 estão na seção "critérios de aceite do MVP" do PDF, mas testam funções de V2 ou V3. Eles seguem a fase da função e não contam como aprovados no aceite do MVP.

## Cobertura da árvore por T01 a T07

Enumeração feita por script sobre a tabela da seção 7, sem executar código do produto:

- O modelo tem **12 critérios, 24 arestas e 16 caminhos completos**, com 3 a 6 respostas cada.
- T01 a T07 alcançam as sete estratégias, mas deixam **9 arestas sem cobertura**: DC1=S, DC2=S, DC3=S, DC3=N, DC4=S, DC4=N, DC8=N, DC10=S e DC10=N.
- `MotorDecisaoTest` e `ModeloTest` usam os 16 caminhos abaixo, que cobrem as 24 arestas.

| # | Caminho | Estratégia |
|---|---|---|
| C01 | DC5=S, DC2=S, DC4=S, DC12=S | Repurchase |
| C02 | DC5=S, DC2=S, DC4=S, DC12=N | Replatform |
| C03 | DC5=S, DC2=S, DC4=N, DC6=S | Rearchitect |
| C04 | DC5=S, DC2=S, DC4=N, DC6=N | Refactor |
| C05 (T02) | DC5=S, DC2=N, DC12=S | Repurchase |
| C06 (T01) | DC5=S, DC2=N, DC12=N | Replatform |
| C07 (T04) | DC5=N, DC7=S, DC9=S, DC11=S | Retain |
| C08 (T05) | DC5=N, DC7=S, DC9=S, DC11=N | Rehost |
| C09 (T03) | DC5=N, DC7=S, DC9=N | Retire |
| C10 | DC5=N, DC7=N, DC8=S, DC1=S, DC3=S, DC6=S | Rearchitect |
| C11 | DC5=N, DC7=N, DC8=S, DC1=S, DC3=S, DC6=N | Refactor |
| C12 | DC5=N, DC7=N, DC8=S, DC1=S, DC3=N | Refactor |
| C13 (T07) | DC5=N, DC7=N, DC8=S, DC1=N, DC6=S | Rearchitect |
| C14 (T06) | DC5=N, DC7=N, DC8=S, DC1=N, DC6=N | Refactor |
| C15 | DC5=N, DC7=N, DC8=N, DC10=S | Rehost |
| C16 | DC5=N, DC7=N, DC8=N, DC10=N | Retain |

## Questões de pesquisa (PDF, seção 14)

| ID | Tema | Depende de | Estado |
|---|---|---|---|
| QA1 | Fidelidade aos dez ativos de [1]: [10 de 10](../research/QA1_FIDELIDADE.md) | Dados publicados sob CC BY 4.0 | VALIDADO |
| QA2 | Cobertura e determinismo | I4, I5 | VALIDADO |
| QA3 | Desempenho e segurança | I7 | NÃO INICIADO |
| QA4–QA6 | Recuperação, explicações e robustez da IA | V3, fornecedor e direitos de uso | NÃO INICIADO |
| QH1–QH6 | Estudo com profissionais | V2, protocolo, TCLE, definição sobre o CEP e gabarito de dois especialistas | NÃO INICIADO |
