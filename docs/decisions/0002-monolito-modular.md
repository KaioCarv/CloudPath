# ADR 0002: Monólito modular por capacidade

- **Estado:** Aceito em 2026-12-22, com a aprovação do plano
- **Relacionados:** RNF08, RNF11; PDF, seção 10

**Contexto.** O PDF propõe um monólito modular, mantido por uma dupla em seis meses.

**Decisão.** Uma aplicação Spring Boot, com um pacote por capacidade (`identity`, `audit` e, nos próximos incrementos, `inventory`, `decisionmodel`, `assessment`, `review`). Camadas internas são criadas só quando têm conteúdo. Entidades JPA podem ficar em `domain`; Spring não. `decisionmodel.domain` será Java puro.

**Alternativas.** Microsserviços: custo operacional sem requisito. Pacotes por camada técnica: enfraquecem as fronteiras de negócio.

**Consequências.** As fronteiras dependem de verificação automática, feita em `ArquiteturaTest`.
