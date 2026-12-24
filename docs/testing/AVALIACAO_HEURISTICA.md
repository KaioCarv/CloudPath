# Avaliação heurística (RNF06)

O PDF pede uma avaliação heurística de Nielsen feita **pelos autores**, antes do estudo. Ela **ainda não foi feita**. Este documento traz o roteiro para vocês e uma inspeção preliminar do assistente de código, que não a substitui.

## Roteiro

Cada autor avalia sozinho, sem ver as anotações do outro nem a seção "Inspeção preliminar". Depois, os dois juntam as listas e combinam a gravidade. Reserve de 1 a 2 horas por pessoa.

1. Use um banco com os dados de demonstração, em 1280 px e em um celular.
2. Faça as tarefas abaixo uma vez para se familiarizar e outra para avaliar.
3. Registre cada problema na tabela, um por linha.

| Tarefa | Conta |
|---|---|
| Cadastrar um sistema com uma tecnologia e uma dependência | Analista |
| Avaliar esse sistema com uma resposta "Desconhecido", sair, voltar e concluir | Analista |
| Trocar uma resposta do início do caminho | Analista |
| Registrar os pré-requisitos de uma recomendação Retire | Analista |
| Confirmar uma recomendação e divergir de outra | Gestor |
| Comparar duas avaliações e emitir o relatório | Gestor |
| Convidar uma pessoa e desativar outra | Administrador |
| Criar, validar e publicar uma versão do modelo | Administrador |

**Heurísticas:** 1. visibilidade do estado; 2. linguagem do mundo real; 3. controle e liberdade; 4. consistência; 5. prevenção de erros; 6. reconhecer em vez de lembrar; 7. eficiência de uso; 8. estética e minimalismo; 9. ajuda para reconhecer e corrigir erros; 10. ajuda e documentação.

**Gravidade:** 0, não é problema; 1, cosmético; 2, menor; 3, maior, corrigir antes do estudo; 4, impede o uso.

| Avaliador | Data | Tela | Problema observado | Heurística | Gravidade | Sugestão |
|---|---|---|---|---|---|---|
| | | | | | | |

**Critério proposto para o aceite do RNF06 no MVP:** as duas avaliações registradas e nenhum problema 3 ou 4 em aberto.

## Inspeção preliminar

Feita pelo assistente de código em 2026-12-24, com base em seis capturas (inventário, sistema, lista de avaliações, avaliação em rascunho, avaliação concluída e comparação) e no código da interface. É uma única inspeção, de quem também escreveu o código. Nenhum usuário foi observado.

| # | Tela | Problema | Heurística | Gravidade sugerida |
|---|---|---|---|---|
| 1 | Avaliação | A situação aparece como "Concluída", enquanto as listas mostram "Aguardando revisão" ou "Revisada" para a mesma avaliação | 4 | 2 |
| 2 | Avaliações do sistema | Duas avaliações iniciadas no mesmo minuto ficam idênticas na lista. A estratégia recomendada só aparece ao abrir cada uma | 6 | 2 |
| 3 | Avaliações | Só há filtro por situação. Com muitos registros, encontrar um sistema exige passar pelo inventário | 7 | 2 |
| 4 | Comparação | As colunas dizem "Avaliação A" e "Avaliação B"; em telas longas é preciso voltar ao topo para lembrar qual é qual | 6 | 1 |
| 5 | Comparação | Os nomes das estratégias estão em inglês. A explicação em português aparece no resultado, mas não na comparação | 2 | 1 |
| 6 | Questionário | Os critérios não têm ajuda própria, além da pergunta do modelo | 10 | 2 |

Nenhum foi corrigido: mudar a interface antes da avaliação dos autores mudaria o que será avaliado.

## Acessibilidade automatizada (RNF07)

Lighthouse 13.9.1 com o Chromium do Playwright, em 2026-12-24: **100 em acessibilidade nas 16 telas medidas**, 2 públicas e 14 com sessão. O questionário foi medido em modo de leitura; o modo de resposta é coberto pelo axe no E2E. Desempenho de 97 a 100 nas quatro medições com sessão, duas delas simulando celular. A página de login obteve 74 na simulação de celular, em uma única medição feita com a máquina ocupada.

Boas práticas: 96 nas telas com sessão, por causa de uma violação de CSP provocada pela biblioteca de validação. Foi corrigida e passou a ser verificada no E2E; a nota não foi medida de novo.

O Lighthouse e o axe detectam só parte dos problemas. Falta o teste com leitor de tela, que depende de uma pessoa.
