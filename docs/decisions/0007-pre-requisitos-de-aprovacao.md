# ADR 0007: Pré-requisitos de aprovação

- **Estado:** Aceito em 2026-12-24 (D3)
- **Relacionados:** RF12, RN05, RN06, RN07, RN11; L2, L3, L33 a L37; PDF, seções 5, 8 e 11; ADRs 0001 e 0005

**Contexto.** A RN06 bloqueia a aprovação quando há restrição legal ou contratual conhecida, mas a árvore só pergunta sobre isso (DC11) em 2 dos 16 caminhos. A RN07 exige plano de desativação para Retire já no MVP, e o módulo de planos é da V2. O gestor também pode divergir para Retire.

**Decisão dos autores.** A restrição é declarada pelo analista ao concluir, fora da árvore. O que falta para aprovar é registrado como pré-requisito e depende da estratégia que o gestor vai aprovar:

| Pré-requisito | Exigido quando | Quem registra |
|---|---|---|
| Análise da restrição | A restrição foi declarada, ou DC11 = SIM no caminho | Gestor que não seja o autor |
| Plano de desativação | A estratégia a aprovar é Retire | Analista |
| Verificação das dependências | A estratégia a aprovar é Retire | Analista |

"Não verificada" gera aviso e não bloqueia. Aprovar registra uma decisão: nada é desativado nem migrado.

**Detalhes adotados na implementação**

- A recomendação nunca muda. Cada revisão é uma linha nova e numerada, e vale a última.
- Revisões e pré-requisitos são só de inserção, também para o dono das tabelas. Corrigir é registrar de novo; assim, sabe-se o que o gestor tinha à vista ao decidir.
- A situação da aprovação é derivada, nunca gravada. `BLOQUEADA` significa que falta algo para confirmar a recomendação; divergir para outra estratégia ainda pode ser possível.
- O banco garante a declaração na conclusão, a segregação entre autor e revisor (RN11), a divergência com motivo e alternativa diferente (RN05) e a sequência das revisões.
- A presença dos pré-requisitos (RN06 e RN07) é verificada só pela aplicação. Como nenhum registro é apagado, o que já foi atendido não deixa de estar entre a verificação e a gravação.

**Alternativas.** Acrescentar perguntas à árvore: mudaria o modelo científico. Deixar o bloqueio só como aviso: não atende às RN06 e RN07.

**Consequências**

- O DC11 é o único critério que o código conhece pelo nome, e só para a aprovação: o motor continua sem conhecer nenhum. Uma versão própria do modelo que dê outro sentido ao código DC11 produziria uma exigência indevida.
- Avaliações concluídas antes do I6 não têm declaração e não podem recebê-la. Aparecem como "Não declarada", com aviso, e podem ser revisadas.
- O sistema verifica que o parecer, o plano e a verificação existem, não a qualidade deles.
