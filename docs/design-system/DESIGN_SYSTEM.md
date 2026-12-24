# Design system do CloudPath

Fonte dos tokens: `frontend/src/styles/tokens.css`. Este documento explica o uso.

## Princípios

1. **Decisão verificável.** Toda recomendação mostra origem, versão e estado.
2. **Densidade com clareza.** Ferramenta de trabalho: pouco texto decorativo, nada de indicador inventado.
3. **Cor confirma, não informa sozinha.** Estado sempre tem texto, com ícone quando ajuda.
4. **Um destaque por vez.** A cor primária marca a ação principal e o item atual.

## Marca

Símbolo: um caminho que se bifurca a partir de um nó e termina dentro do contorno de uma nuvem. Componente `Logo`, em `currentColor`, o que garante a versão monocromática. Área livre mínima: metade da altura do símbolo.

## Tokens

### Cores

O tema padrão do Tailwind foi desligado. Só existem as cores abaixo.

| Token | Valor | Uso | Contraste sobre branco |
|---|---|---|---|
| `primaria` | `#2563EB` | Ação principal, item atual, foco | 5,17:1 |
| `primaria-forte` | `#1D4ED8` | Hover, links | 6,70:1 |
| `primaria-suave` | `#EFF6FF` | Fundo de seleção e informação | n/a |
| `fundo` | `#F8FAFC` | Página | n/a |
| `superficie` | `#FFFFFF` | Painéis e campos | n/a |
| `texto` | `#0F172A` | Texto principal | 17,85:1 |
| `texto-secundario` | `#475569` | Apoio | 7,58:1 |
| `divisoria` | `#E2E8F0` | Só separação decorativa | 1,23:1 |
| `contorno` | `#64748B` | Borda de campo e botão | 4,76:1 |
| `sucesso`, `sucesso-suave` | `#166534`, `#F0FDF4` | Confirmação | 7,13:1 |
| `alerta`, `alerta-suave` | `#92400E`, `#FFFBEB` | Pendência, atenção | 7,09:1 |
| `erro`, `erro-suave` | `#B91C1C`, `#FEF2F2` | Falha, ação destrutiva | 6,47:1 |

`divisoria` nunca delimita controle: não alcança os 3:1 exigidos.

### Demais tokens

| Grupo | Regra |
|---|---|
| Tipografia | Inter variável, servida pela aplicação. Base 15 px. Títulos: 24 px na página, 17 px na seção. Pesos 400, 500 e 600 |
| Espaço | Múltiplos de 4 px (escala do Tailwind) |
| Raio | `controle` 6 px; `painel` 10 px |
| Sombra | Só `flutuante`, para menu e diálogo |
| Foco | Contorno de 2 px em `primaria`, afastado 2 px. Nunca remover |
| Alvo de toque | Mínimo de 40 px em botões e campos |
| Quebras | `sm` 640 px, `lg` 1024 px. Abaixo de `lg`, a navegação vira menu |
| Movimento | Só transições de cor e o pulso do esqueleto; desligados com `prefers-reduced-motion` |

## Componentes

| Componente | Estado | Regra |
|---|---|---|
| `Button` | Pronto | Um `primario` por contexto. `perigo` para ação destrutiva. `carregando` bloqueia novo envio e mantém o rótulo |
| `Input`, `FormField` | Pronto | Rótulo visível. `dica` para exigência conhecida antes do envio. Erro ligado por `aria-describedby`. Placeholder não substitui rótulo |
| `Alert` | Pronto | Tons erro, alerta, sucesso e informação, cada um com ícone. Falha usa `role="alert"`; demais, `role="status"` |
| `Select`, `Textarea`, `RadioGroup` | Pronto | Elementos nativos, com o mesmo rótulo, dica e erro do `FormField` (base `Campo`). `Select` sempre tem opção vazia, sem escolha prévia |
| `CheckboxGroup` | Pronto | `fieldset` com legenda; cada opção pode ter dica |
| `Dialog` | Pronto | `<dialog>` nativo para formulário curto ligado à página. Fecha com Esc e devolve o foco a quem o abriu |
| `ConfirmDialog` | Pronto | Para ação que afeta outra pessoa ou é difícil de desfazer, como publicar um modelo. Foco inicial em "Cancelar"; recusa do servidor aparece no diálogo, com links para o que a causou quando houver |
| `Badge` | Pronto | Texto obrigatório |
| `Skeleton` | Pronto | Acompanha texto "Carregando" para leitor de tela |
| `EmptyState`, `ErrorState` | Pronto | Diz o que houve e o próximo passo. Erro mostra o código de correlação |
| `PageHeader` | Pronto | Único `h1` e título da aba. Ações da página em `acoes` |
| `BotaoVoltar` | Pronto | Seta e "Voltar", acima do título das páginas internas. É um link com aparência de botão; o destino é anunciado ao leitor de tela |
| `DescriptionList` | Pronto | Dados de um registro. Campo opcional vazio aparece como "Não informado" |
| `FilterBar` | Pronto | Aplica ao enviar. Filtros ficam na URL e voltam à primeira página |
| `DataTable`, `Pagination` | Pronto | Legenda, cabeçalhos de coluna, rolagem horizontal focável. Página fica na URL |
| `AppShell`, `Logo` | Pronto | Navegação só com o que o perfil acessa e já existe |
| `TabelaDaArvore` | Pronto, em `features/decisionmodel` | Um critério por linha, na ordem do servidor. A pergunta fica sob o código, para que os destinos caibam em 375 px. Estratégia em negrito |
| `Toast`, `Timeline` | Previsto | Criar no incremento que os usar |
| `ListaPaginada` | Pronto | Lista de uma seção de página, com carregando, vazio, erro e paginação |
| `DecisionPath` | Pronto, em `features/assessment` | Critérios respondidos, na ordem do servidor, com contagem e sem percentual. Recolhido abaixo de `lg` |
| `QuestionCard` | Pronto, em `features/assessment` | Uma pergunta por vez. Nenhuma opção vem marcada, salvo a resposta vigente. Avisa o que deixa de valer antes de salvar. O foco vai à nova pergunta |
| `EvidenceBlock` | Pronto, em `features/assessment` | Pergunta, resposta, justificativa e evidência, para leitura |
| `BlocoRecomendacao` | Pronto, em `features/assessment` | Borda de 2 px em `primaria`, exclusiva da saída do modelo. Substitui o `StrategyBadge` previsto |
| `ApprovalStatus` | Pronto, em `features/review` | Situação da aprovação, sempre em texto. Divergir não é erro: usa tom neutro |
| `PainelAprovacao` | Pronto, em `features/review` | Revisão vigente, anteriores e pré-requisitos. Diz o que falta e a quem cabe. Mostra só as ações de quem está conectado |

O menu em telas menores usa o elemento nativo `<dialog>`, que prende e devolve o foco. O Radix, previsto no plano, injeta estilos em linha e exigiria afrouxar a CSP; será reavaliado quando houver componente que o justifique.

## Conteúdos que não se confundem (I5 em diante)

| Conteúdo | Tratamento |
|---|---|
| Recomendação do modelo | Bloco principal, rótulo "Recomendação do modelo" e versão |
| Revisão do gestor | Bloco próprio, borda de 1 px em `contorno`, com autor, data, decisão e motivo |
| Explicação por IA (V3) | Área separada, borda tracejada, rótulo "Conteúdo gerado por IA" |

## Relatório e comparação

- O relatório é uma página comum com estilos de impressão: margens de 16 mm e 14 mm, sem navegação nem botões, título junto do conteúdo que o segue. O PDF é salvo pelo navegador.
- Na comparação, "Igual" ou "Diferente" fica sob o nome do item, em texto. As avaliações A e B aparecem lado a lado também em 375 px, sem rolagem.

## Mensagens

- Dizer o que aconteceu e o que fazer. Ex.: "Muitas tentativas. Tente novamente em 15 minutos."
- Não culpar a pessoa nem expor detalhe técnico.
- Login e recuperação de senha não revelam se a conta existe.
- Botão usa verbo: "Entrar", "Tentar novamente".

## Verificação

Cada tela passa por Testing Library, Playwright com axe em 1280 px e 375 px, percurso por teclado e inspeção da captura. Resultado automático sem violações não equivale a conformidade com a WCAG 2.2 AA.
