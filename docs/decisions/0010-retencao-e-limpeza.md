# ADR 0010: Retenção e limpeza diária

- **Estado:** Aceito em 2026-12-24 (D10). Ampliado na mesma data com os links de senha (D15) e a auditoria sem consulta (D18)
- **Relacionados:** RNF02, RNF03, RNF10; ADRs 0003, 0004, 0005, 0009 e 0011

**Contexto.** O PDF pede retenção definida, sem fixar prazos. Até o I6, nada era apagado do banco.

**Decisão dos autores**

| Dado | Prazo | Contado a partir de |
|---|---|---|
| Auditoria | 365 dias | Data da ocorrência |
| Sessão de autenticação | 30 dias | Expiração ou revogação, o que vier antes |
| Link de senha, usado ou não | 30 dias | Vencimento do link |
| Sistema excluído, sem nenhuma avaliação | 90 dias | Exclusão |
| Sistema com avaliação | Permanece arquivado | n/a |

A limpeza é diária, automática, registrada e separada por organização. Os prazos são configuráveis.

**Auditoria (D18).** Continua obrigatória no MVP, com retenção de 365 dias, mesmo sem rota de consulta. `GET /api/auditoria`, que o plano previa e o PDF não pede, saiu do MVP. Até haver uma tela, a consulta é feita por SQL, por quem administra o banco.

**Detalhes adotados na implementação**

- **A aplicação continua sem permissão de DELETE** nessas tabelas. Ela executa quatro funções do banco que só alcançam a organização definida na transação.
- **Mínimos impostos pelo banco e pela configuração:** 30 dias para auditoria, 1 para sessões, 1 para links de senha e 7 para sistemas. Um prazo menor impede a API de iniciar.
- **Rascunho também conta como avaliação** e mantém o sistema arquivado.
- **Sistema que ainda é destino de uma dependência fica,** pois apagá-lo alteraria um sistema arquivado. Uma cadeia de sistemas vencidos sai na mesma execução.
- **Sessão em vigor nunca perde tokens já trocados:** são eles que permitem detectar reuso (ADR 0004).
- **Link de senha** já não vale desde o uso ou o vencimento. A limpeza só remove o registro.
- **Horário:** a partir das 3h de Brasília. A API verifica a cada 15 minutos se falta a limpeza do dia. Se estava desligada às 3h, limpa cerca de um minuto depois de iniciar.
- **Registro:** `execucao_retencao` guarda, por organização e dia, os prazos aplicados e as quantidades removidas, ou a falha. Cada sistema apagado gera `SISTEMA_EXPURGADO` na auditoria, sem ator e sem o nome.
- **Falha:** é desfeita por inteiro naquela organização, não afeta as outras e é tentada de novo em 15 minutos.
- **Várias instâncias:** uma trava por organização impede limpeza em dobro.

**Alternativas**

- `pg_cron` ou agendador externo: exigiria outra imagem ou outro serviço, sem ligação com a configuração e o log da aplicação.
- Permissão de DELETE para a aplicação: enfraqueceria o ADR 0005 para todas as rotas.

**Consequências.** A trilha de auditoria deixa de ser permanente: depois de 365 dias, não há como saber quem fez uma ação. A autoria de avaliações e revisões não depende dela, pois está nas próprias tabelas. O que já saiu do banco pode continuar em backups por até 90 dias ([ADR 0011](0011-backup-cifrado.md)).
