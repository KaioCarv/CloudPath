# ADR 0001: Transições do critério DC6

- **Estado:** Aceito
- **Registrado em:** 2026-12-22
- **Relacionados:** RF09, RF14, T06, T07, QA1; PDF v0.3, seções 7, 13, 14 e 15

## Contexto

O PDF v0.3 (seção 7) aponta uma divergência interna no artigo [1]:

- a Figura 2 direciona DC6 = SIM para Rearchitect e DC6 = NÃO para Refactor;
- o exemplo textual da seção 4.3 informa DC6 = SIM e conclui Refactor.

O PDF adotou a figura como baseline provisória e pediu confirmação.

## Decisão

| Resposta a DC6 | Estratégia |
|---|---|
| SIM | Rearchitect |
| NÃO | Refactor |

A tabela da seção 7 do PDF é a regra correta, e T06 e T07 deixam de ser provisórios.

## Origem da confirmação

| Fonte | Situação |
|---|---|
| Esclarecimento do responsável pelo projeto, transmitido no Prompt Mestre: o exemplo da seção 4.3 contém um erro de digitação | Recebido |
| Leitura direta do artigo [1] nesta implementação | **Não realizada**: o artigo não está no repositório |
| Errata publicada do artigo [1] | **Desconhecida**: nenhuma foi apresentada |

Esta decisão se apoia na confirmação do projeto. Ela não equivale a uma errata nem a uma verificação documental.

**Evidência posterior (2026-12-24).** O material complementar do artigo (doi:10.5281/zenodo.15062217) traz as respostas dos dez ativos. Os quatro que passam por DC6 seguem a regra adotada: três com Sim, Rearchitect; um com Não, Refactor. Ver [QA1](../research/QA1_FIDELIDADE.md). As linhas acima registram a situação na data da decisão.

## Consequências

- O modelo `WER-2025-v1` será carregado com essas transições.
- O PDF original permanece inalterado.
- A divergência e sua resolução devem constar na análise de fidelidade (QA1), como prevê a seção 7 do PDF.
- Se surgir evidência contrária, será criada uma nova versão do modelo. A versão publicada não será editada.

## Alternativa rejeitada

Seguir o exemplo textual da seção 4.3: contraria a Figura 2 e a confirmação recebida.
