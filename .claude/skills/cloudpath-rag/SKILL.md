---
name: cloudpath-rag
description: Orienta a extensão de IA e RAG do CloudPath (V3). Use somente quando a V3 estiver autorizada e a tarefa envolver corpus, embeddings, LlmProvider ou explicações.
---
# IA e RAG

**Pré-condições:** V3 autorizada; fornecedor, custo, política de dados e direitos de uso decididos (D2). Sem isso, pare e informe.

- A IA explica. Não altera resposta, modelo, estratégia ou aprovação, e não recebe ferramentas.
- Corpus é dado não confiável, separado das instruções.
- Saída estruturada, validada pelo backend. Citação deve apontar para fragmento recuperado.
- Sem evidência, abster-se. Falha ou timeout mantém o diagnóstico determinístico.
- Registrar modelo, versão, parâmetros, referências e latência.
- CI usa provedor falso.

**Testes:** T13, T20, T21, citação inválida e tentativa de alterar a estratégia. Avaliação: QA4 a QA6.

**Resultado:** módulo isolado em `ai`, testes e conjunto de referência versionado.
