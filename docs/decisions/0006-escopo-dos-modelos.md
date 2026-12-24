# ADR 0006: Escopo dos modelos de decisão

- **Estado:** Aceito em 2026-12-24 (D1)
- **Relacionados:** RF09, RF14, RN01, RNF02, RNF05, RNF15; L1; PDF, seções 5 a 8 e 11; ADRs 0001, 0003 e 0005

**Contexto.** O PDF não liga `modelo_decisao` a uma organização, mas restringe o administrador à sua. Sem escopo, o administrador de uma organização publicaria modelos para todas.

**Decisão dos autores.** `WER-2025-v1` é global e somente leitura. Cada nova versão pertence à organização que a criou.

**Detalhes adotados na implementação**

- `organizacao_id` nulo identifica o modelo global. Ele é gravado pela migration, e nenhuma escrita da aplicação o alcança.
- Duas políticas de RLS: `isolamento_organizacao`, para ler e escrever o que é da organização, e `leitura_global`, só de leitura. Sem organização definida, nem o modelo global aparece.
- `no_decisao` e `transicao` não repetem `organizacao_id`: a política consulta o modelo. Uma cópia nula ou divergente abriria duas verdades sobre o mesmo dado.
- Toda versão nova parte da cópia de uma versão publicada, registrada em `modelo_base_id`. Assim, a origem de cada árvore é rastreável.
- O rascunho só é visível ao administrador. Pode ficar incompleto; a árvore é validada antes de publicar.
- O modelo publicado é imutável para a aplicação e para o dono das tabelas (ADR 0005). A publicação espera as edições em curso, e vice-versa.
- O nome da versão chama-se `identificador`, porque `versao` é sempre o controle de concorrência. Não se repete na organização nem coincide com o do modelo global.

**Alternativas.** Modelos só globais: exigiriam um administrador da plataforma, que o PDF não prevê. Uma cópia do modelo por organização: a mesma versão científica existiria várias vezes, e a comparação entre avaliações perderia a referência comum.

**Consequências.** Corrigir ou acrescentar um modelo global exige migration. Uma organização não usa o modelo criado por outra.
