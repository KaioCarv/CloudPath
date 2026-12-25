# ADR 0009: Senha por link de uso único

- **Estado:** Aceito em 2026-12-23 (D7). Ampliado em 2026-12-24 com a troca autenticada (D14) e o encerramento dos links (D15)
- **Relacionados:** RF23, RNF01, RNF10; PDF, seções 4, 5, 11 e 12; ADRs 0003, 0004 e 0010

**Contexto.** O PDF pede token de redefinição de uso único, guardado como hash e com expiração curta. Não define a senha inicial nem o envio de e-mail (L9).

**Decisão dos autores.** A pessoa define a própria senha por um link de uso único. Mailpit em desenvolvimento e SMTP configurável.

**Detalhes adotados na implementação**

- Um mecanismo para dois casos: `CONVITE` (24 h) e `REDEFINICAO` (30 min). Token de 256 bits; o banco guarda só o SHA-256.
- No máximo um link vigente por pessoa, garantido por índice único. Gerar outro invalida o anterior.
- O token vai no fragmento da URL (`/definir-senha#...`), que o navegador não envia ao servidor. O endereço vem da configuração, nunca do cabeçalho `Host`.
- Definir a senha encerra todas as sessões da pessoa, zera os bloqueios de login da conta e envia um aviso.
- A solicitação responde 202 antes de consultar a conta. O trabalho segue em segundo plano, para que conteúdo e tempo não revelem se o e-mail existe.
- O administrador só reenvia convite a quem ainda não tem senha. Quem já tem usa "Esqueci minha senha".
- Senha com 12 a 128 caracteres, fora das 5.000 mais comuns com esse tamanho, sem o nome do produto nem o do e-mail.

**Ampliação de 2026-12-24.** Os autores decidiram manter a recuperação por e-mail e acrescentar a troca de senha por quem está com a sessão aberta (D14). Decidiram também que o link deixa de valer imediatamente após o uso ou o vencimento e que só o hash é armazenado (D15).

- **Troca autenticada:** `POST /api/auth/senha/alterar`, para qualquer perfil, só na própria conta. Exige a senha atual, porque a sessão sozinha pode estar em um navegador esquecido aberto. A nova segue a mesma política e deve ser diferente da atual.
- **Senha atual errada:** 400 no campo, sem encerrar a sessão, com registro na auditoria. As falhas contam no mesmo limite do login, para que esta rota não ofereça tentativas a mais.
- **Depois da troca:** todas as sessões são revogadas e quem trocou recebe uma nova, na mesma transação. Links pendentes são invalidados, e a pessoa é avisada por e-mail.
- **Trocas simultâneas:** só vale se a senha ainda for a que foi conferida. A outra é recusada.
- **Uso do link:** a gravação da senha e o consumo do link ocorrem na mesma transação.
- **Vencimento do link:** é verificado a cada uso, na API e no banco. Não depende de nenhuma rotina.
- **Garantia no banco:** link usado ou substituído não pode voltar a valer, link vencido não pode ser marcado como usado e a coluna do token só aceita os 32 bytes do hash.
- **Exclusão:** 30 dias após o vencimento, na limpeza diária ([ADR 0010](0010-retencao-e-limpeza.md)).

**Alternativa.** Senha provisória criada pelo administrador: um terceiro a conheceria, e ações auditadas perderiam a autoria inequívoca.

**Consequências.** Sem SMTP, ninguém novo entra; o administrador é avisado quando o convite não sai. Uma falha no envio da redefinição só aparece no log, pois informá-la revelaria a conta. Quem controla a caixa de e-mail controla a conta.
