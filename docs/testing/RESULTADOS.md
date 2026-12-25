# Resultados de testes

Somente execuções reais. Ambiente: Windows 11, Java 21.0.11, Node 24.11.1, Docker 27.4.0, PostgreSQL 18 (`postgres:18-alpine`).

## Incremento 1, 2026-12-22

| Verificação | Comando | Resultado |
|---|---|---|
| Backend | `./mvnw verify` | 70 testes, 0 falhas |
| Frontend | `npm run verificar` | Formato, lint, tipos e build sem erros; 13 testes, 0 falhas |
| E2E e axe | `npm run e2e` | 18 testes (9 em 1280 px e 9 em 375 px), 0 falhas |
| Renovação em duas abas | `npx playwright test -g "duas abas" --repeat-each=10` | 20 execuções, 0 falhas |
| Subida a partir dos arquivos versionáveis, volume e `.env` novos | `docker compose up --build -d --wait` | 3 serviços saudáveis em 41 s, com cache de camadas |
| Segredos | gitleaks 8.30.1, modo `dir` | Nenhum encontrado |
| Workflow | actionlint 1.7.12 | Sem erros |
| Imagens finais | Trivy 0.77.0, HIGH e CRITICAL | 0 nas duas |
| `pom.xml`, `package-lock.json`, Dockerfiles | Trivy 0.77.0, HIGH e CRITICAL | 0 |

### Sabotagem controlada

| Proteção removida em cópia temporária | Resultado |
|---|---|
| Organização local à transação | `conexaoReaproveitadaNaoConservaAOrganizacao` falhou |
| `@PreAuthorize` e detecção de reuso | 8 falhas |
| `FORCE` em `usuario`, trigger parcial, UPDATE em `organizacao` | 5 falhas |

Executada antes da revisão da regra de reuso.

### Defeitos encontrados e corrigidos

1. **Sessão encerrada ao recarregar durante a renovação.** Falhou em 1 de 18 no E2E do clone limpo. Causa confirmada na auditoria. Ver [ADR 0004](../decisions/0004-sessao-com-tokens-opacos.md).
2. **Vulnerabilidades críticas na imagem do nginx.** Substituída por `nginx:1.30.7-alpine-slim`, sem root e atualizada.
3. **Falta de tela para erro inesperado** no frontend.

### Não verificado

- Leitor de tela, Lighthouse e outros navegadores além do Chromium.
- Contraste e teclado: cobertos por axe, pelo percurso automatizado e pela inspeção das capturas; sem auditoria manual completa.
- Diferença de tempo entre conta existente e inexistente no login.
- ASVS, ZAP, carga e restauração de backup: I7.

## Atualização do nginx para 1.30.9, 2026-12-22

Stack isolada, com volume novo e a imagem `nginx:1.30.9-alpine-slim`.

| Verificação | Comando | Resultado |
|---|---|---|
| Subida | `docker compose up --build -d --wait` | 3 serviços saudáveis; `nginx -v` informa 1.30.9 |
| E2E e axe | `npm run e2e` | 18 testes, 0 falhas |
| Imagem do frontend | Trivy 0.77.0, HIGH e CRITICAL | 0 |
| Segredos no histórico | gitleaks 8.30.1, modo `git` | Nenhum encontrado |
| Workflow | actionlint 1.7.12 | Sem erros |
| `dependabot.yml` | Esquema `dependabot-2.0` do SchemaStore | Válido |

O CI do GitHub, com CodeQL, passou no commit `efb5d44`, anterior a esta atualização. O Dependabot está ativo; seus bloqueios seguem o [ADR 0008](../decisions/0008-versoes-da-stack.md).

## Incremento 2, 2026-12-23

Mesmo ambiente do I1, com Mailpit 1.35.1. Linha de base antes das mudanças: 70 testes do backend, 0 falhas. O E2E usou uma stack isolada, com volume e `.env` novos.

| Verificação | Comando | Resultado |
|---|---|---|
| Backend | `./mvnw verify` | 133 testes, 0 falhas |
| Frontend | `npm run verificar` | Formato, lint, tipos e build sem erros; 22 testes, 0 falhas |
| E2E e axe | `npm run e2e` | 24 testes (12 em 1280 px e 12 em 375 px), 0 falhas, em duas rodadas seguidas |
| Teste T10 do E2E, após a correção 1 | `npx playwright test identidade.spec.ts -g "T10" --repeat-each=10 --workers=4` | 20 execuções, 0 falhas |
| Imagens do backend e do frontend | Trivy 0.77.0, HIGH e CRITICAL | 0 nas duas |
| Imagem do Mailpit, só local | Trivy 0.77.0, HIGH e CRITICAL | 0 críticas; 1 HIGH em 3 pacotes. Ver [segurança](../architecture/SEGURANCA.md#riscos-conhecidos) |
| Segredos | gitleaks 8.30.1, modo `dir` | Nenhum encontrado |
| Workflow | actionlint 1.7.12 | Sem erros |
| Log da API durante o E2E | Busca por endereço de e-mail e por link de senha | Nenhuma ocorrência |

### Sabotagem controlada

| Proteção removida em cópia temporária | Resultado |
|---|---|
| Uso único do link, revogação de sessões, bloqueio da linha no login, lista de senhas comuns, liberação do limite de login, contagem de administradores, invalidação de links | 12 falhas, ao menos uma por proteção |
| Serialização das alterações de usuários | Dois administradores se desativaram mutuamente em 25 de 25 repetições; com a proteção, em nenhuma de 25 |

### Defeitos encontrados e corrigidos

1. **Login desfeito por uma renovação em andamento (herdado do I1).** Falhou em 1 de 24 no E2E. O trace mostrou o 401 de uma renovação sem sessão apagando os cookies do login recém-concluído. O teste `renovacaoRecusadaNaoAlteraCookies` falha no código antigo. Ver [ADR 0004](../decisions/0004-sessao-com-tokens-opacos.md).
2. **E2E com seis logins simultâneos na mesma conta.** Falhou em 1 de 6. O limite de 5 tentativas conta as que estão em andamento; confirmado com 4, 5, 6 e 8 logins simultâneos. O teste passou a entrar em sequência, e o comportamento consta dos riscos conhecidos.

### Não verificado

- Envio por um servidor SMTP real com TLS. Foi testada a recusa quando o servidor não oferece STARTTLS.
- Diferença de tempo entre conta existente e inexistente na recuperação de senha.
- Leitor de tela, Lighthouse e outros navegadores além do Chromium.
- CI do GitHub: depende de push.

## Incremento 3, 2026-12-23

Mesmo ambiente do I2. O E2E usou uma stack isolada, com volume e senhas novos. Resultados da versão final, já com os valores definidos na [D13](../PLANO.md#9-decisões-da-dupla).

| Verificação | Comando | Resultado |
|---|---|---|
| Backend | `./mvnw verify` | 249 testes, 0 falhas |
| Frontend | `npm run verificar` | Formato, lint, tipos e build sem erros; 34 testes, 0 falhas |
| E2E e axe | `npm run e2e` | 32 testes (16 em 1280 px e 16 em 375 px), 0 falhas, em três rodadas seguidas após as correções; na primeira e na terceira, com a API recém-reiniciada, e na terceira também com outras tarefas em execução |
| Atualização do I2 para o I3 | Banco criado pela imagem do I2, depois a do I3 | Migration `V3` aplicada; 8 usuários mantidos; reinício não duplica os dados sintéticos |
| Imagens do backend e do frontend | Trivy 0.77.0, HIGH e CRITICAL | 0 nas duas |
| Segredos | gitleaks 8.30.1, modo `dir` | Nenhum encontrado |
| Log da API durante o E2E | Busca por e-mail, link de senha e textos digitados | Nenhuma ocorrência |

### Sabotagem controlada

Proteções removidas juntas em cópia temporária: bloqueios de exclusão e vínculo, busca do item pelo sistema, conferência de versão, perfil de leitura, perfil de remoção, FK composta do destino e `security_invoker` da visão. Resultado: 16 falhas, ao menos uma por proteção.

Depois da D13, em duas outras cópias: descrição obrigatória, limite do tipo, CHECK de ambiente, `not null` da descrição, exclusão da lista de dependentes já excluídos e preservação das dependências da origem excluída. Todas detectadas, em 6 falhas.

### Defeitos encontrados e corrigidos

1. **Horário diferente entre a criação e a leitura (herdado do I1).** A resposta trazia mais casas decimais do que o banco guarda. O relógio da aplicação passou a usar microssegundos.
2. **Regiões com o mesmo nome** na página do sistema, apontadas pelo axe. A tabela ganhou nome próprio.
3. **Quatro logins do E2E além do tempo limite de 5 s.** O trace mostrou que concluíram com sucesso: 4,6 s só no login, com seis simultâneos logo após a subida da API. O limite do teste passou a 15 s.
4. **Vitest sem encontrar os testes.** Ocorre sempre que a pasta é aberta como `c:\`, e nunca como `C:\`. É do ambiente e consta do README.
5. **Login recusado por troca do token CSRF (herdado do I1).** Com a API lenta, 3 de 32 testes falharam. O trace mostrou a resposta atrasada de `GET /auth/me` trocando o cookie depois de o login ler o token. O cliente passou a repetir uma vez a escrita recusada por CSRF, com o token atual. O teste de unidade novo falha no código antigo.
6. **Foco perdido ao remover tecnologia ou dependência.** O título recebia o foco antes de o diálogo modal fechar. Medido no Chromium: foco correto em 1 de 8 remoções antes da correção e em 16 de 16 depois, metade delas com a CPU limitada.

### Não verificado

- Filtro por situação diferente de "Sem avaliação": depende das avaliações (I5 e I6).
- Desempenho com inventário grande: I7. O pacote JavaScript tem 540 kB (167 kB comprimido), acima do aviso de 500 kB do Vite.
- Leitor de tela, Lighthouse e outros navegadores além do Chromium.
- actionlint não foi repetido, pois o workflow não mudou. CI do GitHub: depende de push.

## Incremento 4, 2026-12-24

Mesmo ambiente do I3, com jqwik 1.10.2. O E2E usou uma stack isolada, com volume e senhas novos.

| Verificação | Comando | Resultado |
|---|---|---|
| Backend | `./mvnw verify` | 371 testes, 0 falhas |
| Motor e validador, sem banco | `./mvnw test -Dgroups=unitario` | 0 falhas; T01 a T08, T12, 16 caminhos, 24 arestas e 4 propriedades com 1.000 execuções cada |
| `WER-2025-v1` gravado no banco | `ModeloTest` | Igual ao gabarito transcrito do PDF; os 16 caminhos chegam à estratégia esperada |
| Frontend | `npm run verificar` | Formato, lint, tipos e build sem erros; 42 testes, 0 falhas |
| E2E e axe | `npm run e2e` | 38 testes (19 em 1280 px e 19 em 375 px), 0 falhas, em duas rodadas, uma antes e outra depois do ajuste da tabela |
| Atualização do I3 para o I4 | Banco criado pela imagem do I3, depois a do I4 | Migration `V4` aplicada; conteúdo de 7 tabelas idêntico antes e depois |
| Imagens do backend e do frontend | Trivy 0.77.0, HIGH e CRITICAL | 0 nas duas |
| `pom.xml`, `package-lock.json`, Dockerfiles | Trivy 0.77.0, HIGH e CRITICAL, `--offline-scan` | 0 |
| Segredos | gitleaks 8.30.1, modo `dir` | Nenhum encontrado |
| Log da API durante o E2E | Busca por e-mail, link de senha e textos digitados | Nenhuma ocorrência |

### Sabotagem controlada

Em três cópias temporárias, todas detectadas:

| Proteção removida ou alterada | Resultado |
|---|---|
| DC6 invertido na carga, trigger dos nós e exigência de organização para ler o modelo global | 10 falhas, ao menos uma por proteção |
| Rascunho oculto a quem não administra, validação antes de publicar e perfil de escrita | 10 falhas, ao menos uma por proteção |
| DESCONHECIDO tratado como NÃO e detecção de ciclo | 20 falhas, ao menos uma por proteção |

### Defeitos encontrados e corrigidos

1. **Contrato OpenAPI com esquema errado.** O tipo da versão de base tinha o mesmo nome de um tipo do inventário, e o contrato descrevia o campo com o esquema do outro. Tipo renomeado.
2. **Destinos fora da tela no celular.** Em 375 px, "Se sim" e "Se não" só apareciam com rolagem lateral. A pergunta passou para a coluna do critério. Visto na inspeção das capturas; o axe não acusa.

### Não verificado

- Execução do motor por uma avaliação real, com respostas gravadas: I5.
- Comparação com as respostas originais dos dez ativos do artigo (QA1): depende dos dados.
- Leitor de tela, Lighthouse e outros navegadores além do Chromium.
- actionlint não foi repetido, pois o workflow não mudou. CI do GitHub: depende de push.

## Incremento 5, 2026-12-24

Mesmo ambiente do I4. O E2E usou uma stack isolada, com volume e senhas novos.

| Verificação | Comando | Resultado |
|---|---|---|
| Backend | `./mvnw verify` | 466 testes, 0 falhas |
| QA1, dez ativos do estudo de origem | `./mvnw test -Dtest=FidelidadeQa1Test` | 10 de 10 estratégias e 10 de 10 caminhos ([análise](../research/QA1_FIDELIDADE.md)) |
| Frontend | `npm run verificar` | Formato, lint, tipos e build sem erros; 53 testes, 0 falhas |
| E2E e axe | `npm run e2e` | 44 testes (22 em 1280 px e 22 em 375 px), 0 falhas, em duas rodadas |
| Atualização do I4 para o I5 | Banco criado pela imagem do I4, depois a do I5 | Migration `V5` aplicada; conteúdo de 10 tabelas idêntico antes e depois |
| Imagens do backend e do frontend | Trivy 0.77.0, HIGH e CRITICAL | 0 nas duas |
| `pom.xml`, `package-lock.json`, Dockerfiles | Trivy 0.77.0, HIGH e CRITICAL, `--offline-scan` | 0 |
| Segredos | gitleaks 8.30.1, modo `dir` | Nenhum encontrado |
| Log da API durante o E2E | Busca por e-mail, senha, cookie e textos digitados | Nenhuma ocorrência |

### Sabotagem controlada

Em três cópias temporárias, dez alterações, todas detectadas pelo teste correspondente:

| Proteção removida ou alterada | Resultado |
|---|---|
| Imutabilidade da avaliação, imutabilidade do conteúdo, modelo publicado, recomendação só com conclusão e RLS das respostas | 14 falhas, ao menos uma por proteção |
| Invalidação do caminho, critério fora do caminho, autoria e retrato na conclusão | 8 falhas, ao menos uma por proteção |
| DC6 invertido na carga | A QA1 falha |

### Defeitos encontrados e corrigidos

1. **Dois botões "Sair" na mesma tela**, um da sessão e outro do questionário. O segundo passou a "Voltar às avaliações". Visto ao escrever os testes.
2. **Pergunta longe do topo.** O quadro de dados da avaliação empurrava a primeira pergunta para fora da tela em 375 px. No rascunho em edição, ele virou uma linha. Visto na inspeção das capturas.

Um teste do I4 mudou de comando: `truncate` do modelo passou a usar `cascade`, porque sem ele o PostgreSQL recusa antes, pela FK das novas tabelas. A proteção exigida é a mesma.

### Não verificado

- Situações `BLOQUEADA` e `REVISADA`: I6.
- Desempenho com muitas avaliações: I7.
- Leitor de tela, Lighthouse e outros navegadores além do Chromium.
- actionlint não foi repetido, pois o workflow não mudou. CI do GitHub: depende de push.

## Incremento 6, 2026-12-24

Mesmo ambiente do I5. O E2E usou uma stack isolada, com volume e senhas novos.

| Verificação | Comando | Resultado |
|---|---|---|
| Backend | `./mvnw verify` | 554 testes, 0 falhas |
| Frontend | `npm run verificar` | Formato, lint, tipos e build sem erros; 62 testes, 0 falhas |
| E2E e axe | `npm run e2e` | 48 testes (24 em 1280 px e 24 em 375 px), 0 falhas, em duas rodadas; a segunda após as correções 1 e 2 |
| Atualização do I5 para o I6 | Banco criado pela imagem do I5, com 2 avaliações concluídas e 1 rascunho, depois a do I6 | Migration `V6` aplicada; conteúdo de 13 tabelas idêntico antes e depois, sem contar as duas colunas novas |
| Avaliações concluídas no I5 | Relatório e revisão pela API do I6 | Sem declaração, como previsto (L35). Replatform foi confirmada; Retire foi recusada por falta de plano e verificação |
| Relatório impresso | PDF gerado pelo Chromium a partir da página | Sem navegação nem botões; páginas inspecionadas |
| Imagens do backend e do frontend | Trivy 0.77.0, HIGH e CRITICAL | 0 nas duas |
| `pom.xml`, `package-lock.json`, Dockerfiles | Trivy 0.77.0, HIGH e CRITICAL, `--offline-scan` | 0 |
| Segredos | gitleaks 8.30.1, modo `dir` | Nenhum encontrado |
| Log da API durante o E2E | Busca por e-mail, senha, cookie, link de senha e textos digitados | Nenhuma ocorrência |

### Sabotagem controlada

Em cópias temporárias. Cada proteção foi detectada por ao menos um teste:

| Proteção removida ou alterada | Teste que falha |
|---|---|
| Banco: autor como revisor, autor na análise da restrição, alternativa igual, pré-requisito em rascunho, declaração na conclusão, só inserção nas duas tabelas e RLS de `revisao` | `EsquemaTest` |
| Aplicação: autoria, DC11, exigência conforme a alternativa, auditoria | `RevisaoTest`, `RegrasDeAprovacaoTest` |
| Aplicação: conferência de `versao` | `RevisaoTest`, após a correção 3 |
| Sequência única das revisões e tradução do conflito em 409 | `RevisaoTest`, após a correção 4 |
| Perfis das rotas de revisão e situação `REVISADA` | `AutorizacaoRotasTest`, `RevisaoTest` |

### Defeitos encontrados e corrigidos

1. **Comparação cortada em 375 px.** A avaliação B e o resultado da comparação ficavam fora da tela, atrás de rolagem. O resultado passou para baixo do nome do item, e o E2E confere que a tabela não rola. Visto na inspeção das capturas.
2. **PDF sem margens**, com o conteúdo junto ao corte da página. Visto na inspeção do arquivo.
3. **Teste ausente:** nada cobria uma `versao` à frente da atual, que criaria um salto na sequência das revisões. O código já a recusava.
4. **Teste de concorrência que não provava nada:** passava mesmo sem a restrição do banco, porque as duas requisições raramente coincidiam. Agora uma revisão fica gravada e não confirmada enquanto a outra chega.

Depois dessas correções, os links de retorno viraram o botão "Voltar" em todas as páginas internas, a pedido dos autores. `npm run verificar` (62 testes) e `npm run e2e` (48 testes) foram repetidos, com 0 falhas.

### Não verificado

- Impressão em outros navegadores além do Chromium.
- Desempenho com muitas avaliações e revisões: I7.
- Leitor de tela e Lighthouse.
- actionlint não foi repetido, pois o workflow não mudou. CI do GitHub: depende de push.

## Incremento 7, 2026-12-24

Mesmo ambiente. Linha de base do I6: 554 testes do backend, 62 do frontend e 48 do E2E. Tudo foi executado em stacks isoladas, com volumes próprios e dados sintéticos.

| Verificação | Comando | Resultado |
|---|---|---|
| Backend | `./mvnw verify` | 581 testes, 0 falhas |
| Frontend | `npm run verificar` | Formato, lint, tipos e build sem erros; 64 testes, 0 falhas |
| E2E e axe | `npm run e2e` | 48 testes (24 em 1280 px e 24 em 375 px), 0 falhas, na versão final |
| Atualização de um banco do I6 | Retrato das tabelas antes e depois da `V7` | Nenhum dado alterado |
| Limpeza agendada, na aplicação em execução | Registros vencidos plantados por SQL | Rodou sozinha cerca de 1 min após iniciar. Na organização com dados vencidos, removeu 3 auditorias, 1 sessão e 1 sistema; na outra, nada. Manteve o registro de 364 dias e um sistema avaliado, excluído há 200 dias |
| Carga (RNF04) | k6 2.4.0, 20 usuários, 2 min | p95 de 37 ms; 0 respostas incorretas. [Detalhes](CARGA.md) |
| Carga na versão final | k6 2.4.0, 20 usuários, 40 s | p95 de 46 ms; 0 respostas incorretas |
| Backup e restauração (RNF09) | `scripts/backup.sh`, `scripts/restaurar.sh` | Ver abaixo |
| ZAP baseline, na versão final | `zap-baseline.py` com `infra/zap/baseline.conf` | 0 alertas além dos já analisados. [Detalhes](SEGURANCA_DINAMICA.md) |
| ZAP ativo na API, autenticado | `zap-api-scan.py` | 0 alertas altos ou médios, antes das correções |
| ASVS 5.0.0 | [Checklist](ASVS.md) | Nível 1: 44 atendidos, 20 não se aplicam, 3 dependem da implantação, 3 pendentes |
| Acessibilidade | Lighthouse 13.9.1, 16 telas | 100 em todas. [Detalhes](AVALIACAO_HEURISTICA.md#acessibilidade-automatizada-rnf07) |
| Imagens do backend e do frontend | Trivy 0.77.0, HIGH e CRITICAL | 0 nas duas |
| Dependências e configuração | Trivy 0.77.0, modo `fs`, HIGH e CRITICAL | 0 |
| Segredos | gitleaks 8.30.1, modo `dir` | Nenhum encontrado |
| Workflow | actionlint 1.7.12 | Sem erros |
| Log da API durante o E2E e a carga | Busca por e-mail, texto livre, senha e cookie | Nenhuma ocorrência |

### Ensaio de restauração

Banco de origem com 17 tabelas e cerca de 80 mil linhas. Backup de 3,2 MB, em 2 s. Restauração em um projeto novo do Compose, com volume vazio, em 16 s, incluindo a criação do banco.

- As 17 tabelas têm a mesma contagem e o mesmo hash de conteúdo.
- Permissões, políticas de RLS, triggers, funções, restrições e índices são iguais: 510 itens, após normalizar a forma como o PostgreSQL escreve 18 restrições CHECK.
- A aplicação subiu sobre o banco restaurado, sem migration a aplicar, aceitou login e devolveu o mesmo relatório.
- A segunda tentativa, sobre o banco já preenchido, foi recusada sem alterar nada.

### Sabotagem controlada

| Proteção removida em cópia temporária | Resultado |
|---|---|
| Banco: prazos mínimos, triggers da auditoria, RLS e triggers do registro, condição de avaliação, prazo da família da sessão | 14 falhas em `EsquemaTest` e `RetencaoTest` |
| Aplicação: trava, tratamento de falha por organização, mínimos da configuração, destino de dependência | 7 falhas em `RetencaoTest` |
| Horário da limpeza | 1 falha em `RetencaoTest` |
| Uma vez por dia, prazo com um dia a mais, auditoria do sistema apagado | 6 falhas em `RetencaoTest`, após a correção 6 |
| Violação de CSP, com a versão anterior da interface | E2E falhou, como esperado |

### Defeitos encontrados e corrigidos

1. **HTTP 500 em consulta malformada**, como `?=`. Encontrado pelo ZAP. Agora é 400.
2. **E-mail aceito no cadastro e recusado no envio.** Encontrado pelo ZAP. O convite nunca chegaria.
3. **Sessão anterior continuava válida** após novo login no mesmo navegador. Encontrado no ASVS 7.2.4.
4. **Dados da organização permaneciam na memória da página** quando a sessão expirava. Encontrado no ASVS 14.3.1.
5. **Violação de CSP em todas as telas**, causada pela biblioteca de validação e invisível no console. Encontrada pelo Lighthouse.
6. **Testes da retenção com folga:** não detectavam repetição no mesmo dia nem prazo com um dia a mais. Agora usam o limite exato. Encontrado na sabotagem.
7. **Teste E2E dependente da quantidade de usuários:** procurava uma pessoa só na primeira página da lista. Falhou com a massa da carga; agora abre o endereço dela.
8. **Cabeçalhos e cookies:** prefixos `__Host-` e `__Secure-`, `charset`, HSTS nos arquivos estáticos e isolamento entre origens. O HSTS da página era enviado também em HTTP.

### Não verificado

- **Avaliação heurística pelos autores**, exigida pelo RNF06. O roteiro está pronto.
- **Causa de uma demora de cerca de 8 s**, ocorrida uma vez no E2E e não reproduzida. Ver [carga](CARGA.md#limites-do-resultado).
- Varredura ativa do ZAP depois das correções.
- HTTPS real, com proxy e certificado. O HSTS foi conferido simulando o cabeçalho do proxy.
- Restauração com volume de dados de produção e recuperação para um instante específico.
- Leitor de tela e outros navegadores além do Chromium.

### Depois do push: CI no GitHub, 2026-12-24

Duas execuções falharam antes de o pipeline passar:

1. **Commit `5fd6787`, build do backend.** O Maven Central respondeu `429 Too Many Requests` ao baixar o Maven. Falha externa; o mesmo commit foi construído sem cache a partir de um clone limpo.
2. **E2E, 47 de 48.** O axe apontou contraste insuficiente no botão "Registrar nova revisão", em 375 px. Depois da revisão, o botão muda de estilo com uma transição de cor, e a medição caiu no meio dela. Com a transição desacelerada, a falha ocorreu em 2 de 2 execuções. O verificador agora espera as animações terminarem: o mesmo caso passou, e um contraste ruim permanente, posto de propósito, continuou sendo detectado.

Após a correção 2: `npm run e2e` com 48 testes e 0 falhas; o teste afetado, repetido 16 vezes, com 0 falhas; `npm run verificar` com 64 testes e 0 falhas.

**Resultado final:** a [execução do commit `7a58a64`](https://github.com/KaioCarv/CloudPath/actions/runs/51683022662) passou nos sete jobs: backend, frontend, E2E, segredos e dependências, e CodeQL para Java, JavaScript e TypeScript, e workflows. O job de E2E inclui o ZAP baseline e a verificação de vulnerabilidades críticas nas imagens.

## Fechamento do I7: decisões D14 a D18, 2026-12-24

Mesmo ambiente, em stacks isoladas, com volumes próprios e dados sintéticos. Linha de base: 581 testes do backend, 64 do frontend e 48 do E2E.

| Verificação | Comando | Resultado |
|---|---|---|
| Backend | `./mvnw verify` | 602 testes, 0 falhas |
| Frontend | `npm run verificar` | Formato, lint, tipos e build sem erros; 66 testes, 0 falhas |
| E2E e axe | `npm run e2e` | 50 testes (25 em 1280 px e 25 em 375 px), 0 falhas |
| Atualização de um banco do I7 | Retrato das tabelas antes e depois da `V8` e da troca da imagem do PostgreSQL | Nenhum dado alterado |
| Limpeza agendada dos links, na aplicação em execução | 8 links vencidos há 39 dias e 8 vencidos há 30 min, plantados por SQL | Removeu os 8 primeiros, 4 por organização, e registrou; manteve os outros |
| Proteções do backup | `scripts/testar-backup.sh`, no Git Bash e em Linux (Alpine) | 18 verificações, 0 falhas nos dois |
| Ensaio de restauração | `scripts/ensaiar-restauracao.sh`, no Git Bash e em Linux (Alpine) | Estrutura, permissões e conteúdo idênticos nas 19 tabelas; 17 s no Git Bash |
| Aplicação sobre o backup restaurado | Projeto novo do Compose | Subiu sem migration a aplicar, aceitou login e gerou o relatório das 8 avaliações concluídas |
| Vulnerabilidades nas imagens | Trivy 0.77.0 | Banco, API e interface: nenhuma, de qualquer gravidade. Mailpit: 0 críticas, 3 altas. [Prazos](../architecture/SEGURANCA.md#vulnerabilidades-em-aberto) |
| Dependências e configuração | Trivy 0.77.0, modo `fs`, HIGH e CRITICAL | 0 |
| ZAP baseline | `zap-baseline.py` com `infra/zap/baseline.conf` | 0 alertas além dos já analisados |
| Segredos | gitleaks 8.30.1, modo `dir` | Nenhum encontrado |
| Workflow e scripts | actionlint 1.7.12 e ShellCheck | Sem erros; 2 avisos informativos do ShellCheck, sobre expansão adiada de propósito |
| Log da API durante o E2E | Busca por e-mail, senha e link | Nenhuma ocorrência |
| ASVS 5.0.0, nível 1 | [Checklist](ASVS.md) | 47 atendidos, 20 não se aplicam, 3 dependem da implantação, 0 pendentes |

### Sabotagem controlada

| Proteção removida em cópia temporária | Resultado |
|---|---|
| Conferência da senha atual, revogação das sessões, invalidação dos links, gravação condicionada à senha conferida | 7 falhas em `AlterarSenhaTest` |
| Trigger e CHECK dos links, prazo mínimo, contagem a partir do vencimento, CHECK do registro da limpeza | 4 falhas em `EsquemaTest` e `RetencaoTest` |
| Nomes únicos dos corpos da API | 1 falha em `ArquiteturaTest` |
| Restauração que perde uma política de RLS e altera uma linha | O ensaio falhou e apontou as duas diferenças |

### Defeitos encontrados e corrigidos

1. **Vulnerabilidade crítica na imagem oficial do PostgreSQL** (CVE-2025-68121, no `gosu`). O CI só examinava as imagens do backend e do frontend. A imagem do projeto não tem mais o componente, e o CI examina todas ([ADR 0012](../decisions/0012-correcao-de-vulnerabilidades.md)).
2. **Contrato OpenAPI descrevia errado a alteração de usuário.** Dois corpos com o mesmo nome viraram um só. Encontrado na revisão da diferença do contrato, antes de qualquer entrega. Um teste agora impede nomes repetidos.
3. **`restaurar.sh` podia recriar o contêiner de um banco em uso** antes de recusá-lo, se a configuração tivesse mudado. Os dados não eram afetados. Encontrado ao rodar os scripts em Linux.

### Não verificado

- Restrição de acesso aos backups no macOS.
- Agendamento do backup, que cabe a quem operar o ambiente.
- Seguem pendentes os itens do I7: avaliação heurística, leitor de tela e HTTPS real.

### Depois do push: CI no GitHub, 2026-12-24

A [execução do commit `038c445`](https://github.com/KaioCarv/CloudPath/actions/runs/51692972670) passou nos sete jobs, na primeira tentativa. O job de E2E incluiu as etapas novas: `testar-backup.sh` e `ensaiar-restauracao.sh`, em Ubuntu 24.04, e a verificação de vulnerabilidades críticas em todas as imagens, inclusive a do PostgreSQL.
