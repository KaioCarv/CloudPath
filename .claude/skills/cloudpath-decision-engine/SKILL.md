---
name: cloudpath-decision-engine
description: Orienta mudanças na árvore de decisão, no motor, nas respostas e nas recomendações do CloudPath. Use sempre que tocar em critérios DC1 a DC12, transições, publicação de modelo ou cálculo do caminho.
---
# Motor de decisão

**Fontes:** PDF seções 6 a 8, ADR 0001 e os 16 caminhos em `docs/specification/RASTREABILIDADE.md`.

## Invariantes

- Raiz DC5 em `WER-2025-v1`. DC6: SIM → Rearchitect, NÃO → Refactor.
- A árvore é lida do banco. Nada de if/else por critério.
- Resposta ausente ou DESCONHECIDO: PENDENTE, estratégia nula, próximo critério informado.
- Respostas fora do caminho não influenciam nada.
- Mesmas respostas e versão: mesmo caminho e resultado.
- É um grafo acíclico: um nó pode ter várias entradas.
- Modelo publicado não muda; crie nova versão.

## Validação antes de publicar

Nó inicial do próprio modelo; exatamente uma aresta SIM e uma NÃO por critério; nenhuma saída nas folhas; destinos no mesmo modelo; tudo alcançável; sem ciclos; estratégia válida em cada folha.

## Testes obrigatórios

T01 a T09 e T12; os 16 caminhos; as 24 arestas; propriedades jqwik de determinismo e irrelevância; SQL direto contra modelo publicado.

**Resultado:** motor alterado, testes executados e origem científica registrada. Nunca mude o esperado para acomodar o código.
