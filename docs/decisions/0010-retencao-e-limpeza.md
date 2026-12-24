# ADR 0010: Retenção e limpeza diária

- **Estado:** Aceito em 2026-12-24 (D10)
- **Relacionados:** RNF02, RNF03, RNF10; ADRs 0003, 0004 e 0005

**Contexto.** O PDF pede retenção definida, sem fixar prazos. Até o I6, nada era apagado do banco.

**Decisão dos autores**

| Dado | Prazo | Contado a partir de |
|---|---|---|
| Auditoria | 365 dias | Data da ocorrência |
| Sessão de autenticação | 30 dias | Expiração ou revogação, o que vier antes |
| Sistema excluído, sem nenhuma avaliação | 90 dias | Exclusão |
| Sistema com avaliação | Permanece arquivado | n/a |

A limpeza é diária, automática, registrada e separada por organização. Os prazos são configuráveis.

**Detalhes adotados na implementação**

- **A aplicação continua sem permissão de DELETE** nessas tabelas. Ela executa três funções do banco que só alcançam a organização definida na transação.
- **Mínimos impostos pelo banco e pela configuração:** 30 dias para auditoria, 1 para sessões e 7 para sistemas. Um prazo menor impede a API de iniciar.
- **Rascunho também conta como avaliação** e mantém o sistema arquivado.
- **Sistema que ainda é destino de uma dependência fica,** pois apagá-lo alteraria um sistema arquivado. Uma cadeia de sistemas vencidos sai na mesma execução.
- **Sessão em vigor nunca perde tokens já trocados:** são eles que permitem detectar reuso (ADR 0004).
- **Horário:** a partir das 3h de Brasília. A API verifica a cada 15 minutos se falta a limpeza do dia. Se estava desligada às 3h, limpa cerca de um minuto depois de iniciar.
- **Registro:** `execucao_retencao` guarda, por organização e dia, os prazos aplicados e as quantidades removidas, ou a falha. Cada sistema apagado gera `SISTEMA_EXPURGADO` na auditoria, sem ator e sem o nome.
- **Falha:** é desfeita por inteiro naquela organização, não afeta as outras e é tentada de novo em 15 minutos.
- **Várias instâncias:** uma trava por organização impede limpeza em dobro.

**Alternativas**

- `pg_cron` ou agendador externo: exigiria outra imagem ou outro serviço, sem ligação com a configuração e o log da aplicação.
- Permissão de DELETE para a aplicação: enfraqueceria o ADR 0005 para todas as rotas.

**Consequências.** A trilha de auditoria deixa de ser permanente: depois de 365 dias, não há como saber quem fez uma ação. A autoria de avaliações e revisões não depende dela, pois está nas próprias tabelas. O que já saiu do banco pode continuar em backups antigos.

**Em aberto.** Links de senha vencidos e o prazo de guarda dos backups não fazem parte da decisão. Os links permanecem no banco, só como hash.
