# ADR 0005: Imutabilidade no banco

- **Estado:** Aceito em 2026-12-22, com a aprovação do plano
- **Relacionados:** RNF10, RNF15, RN04, T16; PDF, seções 5 e 11

**Decisão.** Duas barreiras: `cloudpath_app` não recebe a permissão, e triggers rejeitam a operação mesmo para o dono das tabelas.

**Aplicação.** Auditoria no I1; modelos publicados no I4; avaliações, respostas e recomendações no I5; revisões e pré-requisitos de aprovação, só de inserção, no I6. Em conteúdo congelado, INSERT também é bloqueado.

**Exceção, desde o I7.** Registros de auditoria com mais de 365 dias saem na limpeza diária ([ADR 0010](0010-retencao-e-limpeza.md)). UPDATE e TRUNCATE continuam proibidos. DELETE só ocorre pela função de limpeza, e o banco recusa apagar registro com menos de 30 dias.

**Limite.** Um superusuário do PostgreSQL pode desativar triggers. A proteção cobre a aplicação e o dono do esquema em uso normal, não a administração do servidor.
