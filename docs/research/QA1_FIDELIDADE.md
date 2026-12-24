# QA1: fidelidade ao estudo de origem

**Questão (PDF, seção 14).** O CloudPath reproduz as estratégias e os caminhos dos dez ativos do artigo [1]?

**Resultado, em 2026-12-24.** Concordância em 10 de 10 estratégias e em 10 de 10 caminhos. Nenhuma divergência.

## Dados

| Item | Valor |
|---|---|
| Fonte | *Supplementary Material - Requirements of a Guide to Cloud Migration Strategies for Legacy Software Assets in Software Ecosystems*, [doi:10.5281/zenodo.15062217](https://doi.org/10.5281/zenodo.15062217) |
| Publicação | Zenodo, 2025-03-21, acesso aberto. Autoria registrada no depósito: "Anonymous" |
| Licença | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) |
| Arquivo | `dataset.xlsx`, MD5 `5cdf005d76459bf8579020fedf6c992a`. A cópia fornecida pelos autores do projeto é idêntica à do depósito |
| Recorte | Aba *Validation*: dez ativos, respostas a DC1 a DC12 e estratégia |
| No repositório | [qa1_dez_ativos.csv](qa1_dez_ativos.csv), com os valores originais em inglês. A única mudança foi de formato, de planilha para CSV |

A planilha completa não é versionada: traz conteúdo que a QA1 não usa e metadados internos do arquivo.

`NA` indica critério não percorrido. Não é "Não" nem "Desconhecido", e por isso não é enviado à aplicação.

## Procedimento

O teste `FidelidadeQa1Test` usa a API e o modelo `WER-2025-v1` lido do banco. Para cada ativo:

1. cria um sistema e uma avaliação;
2. responde o critério que a aplicação pede, com o valor do estudo. Se ela pedir um critério marcado como `NA`, o teste falha;
3. conclui a avaliação;
4. compara a estratégia registrada com a do estudo;
5. compara os critérios percorridos e suas respostas com os do estudo.

Para repetir, em `backend/`, com o Docker ativo: `./mvnw test -Dtest=FidelidadeQa1Test`.

O teste é sensível ao que mede: com as saídas de DC6 invertidas em uma cópia, ele falha.

## Resultado por ativo

| Ativo | Caminho | Estudo | CloudPath | Caminho na [matriz](../specification/RASTREABILIDADE.md) |
|---|---|---|---|---|
| A1 | DC5 Sim, DC2 Não, DC12 Sim | Repurchase | Repurchase | C05 |
| A2 | DC5 Sim, DC2 Não, DC12 Não | Replatform | Replatform | C06 |
| A3 | DC5 Não, DC7 Não, DC8 Sim, DC1 Sim, DC3 Sim, DC6 Sim | Rearchitect | Rearchitect | C10 |
| A4 | DC5 Não, DC7 Não, DC8 Sim, DC1 Sim, DC3 Sim, DC6 Não | Refactor | Refactor | C11 |
| A5 | DC5 Não, DC7 Sim, DC9 Não | Retire | Retire | C09 |
| A6 | DC5 Não, DC7 Sim, DC9 Sim, DC11 Sim | Retain | Retain | C07 |
| A7 | DC5 Não, DC7 Sim, DC9 Sim, DC11 Não | Rehost | Rehost | C08 |
| A8 | DC5 Sim, DC2 Sim, DC4 Não, DC6 Sim | Rearchitect | Rearchitect | C03 |
| A9 | DC5 Não, DC7 Não, DC8 Sim, DC1 Sim, DC3 Não | Refactor | Refactor | C12 |
| A10 | Igual a A3 | Rearchitect | Rearchitect | C10 |

A planilha não registra a ordem das respostas. A ordem acima é a da árvore; a comparação é do conjunto de critérios e respostas.

## Divergência do DC6

O PDF v0.3 (seção 7) registra uma contradição no artigo: a Figura 2 leva DC6 = Sim a Rearchitect, e o exemplo da seção 4.3 leva a Refactor. O projeto adotou a figura ([ADR 0001](../decisions/0001-dc6-rearchitect-refactor.md)).

Os dados do estudo concordam com a figura nos quatro ativos que passam por DC6: Sim em A3, A8 e A10, todos Rearchitect; Não em A4, Refactor. É evidência documental a favor da decisão, mas não equivale a uma errata.

## Limitações

- **Mede a implementação, não a qualidade da recomendação.** As estratégias do estudo vieram da mesma árvore. A concordância mostra que o CloudPath a reproduz, não que a estratégia seja a melhor para o ativo.
- **Cobertura parcial.** Os dez ativos alcançam as sete estratégias, mas passam por 9 dos 16 caminhos. Não aparecem DC10 nem as respostas DC1 = Não, DC4 = Sim e DC8 = Não. Os outros sete caminhos são cobertos por cenários sintéticos (`ArvoreWer`), transcritos da especificação.
- **Amostra pequena**, de um único ecossistema de software.
- O artigo [1] não está no repositório. A ligação entre ele e o material complementar vem da seção de referências do PDF v0.3.
