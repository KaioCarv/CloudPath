# ADR 0009: Senha por link de uso único

- **Estado:** Aceito em 2026-12-23 (D7)
- **Relacionados:** RF23, RNF01, RNF10; PDF, seções 4, 5, 11 e 12; ADRs 0003 e 0004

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

**Alternativa.** Senha provisória criada pelo administrador: um terceiro a conheceria, e ações auditadas perderiam a autoria inequívoca.

**Consequências.** Sem SMTP, ninguém novo entra; o administrador é avisado quando o convite não sai. Uma falha no envio da redefinição só aparece no log, pois informá-la revelaria a conta. Quem controla a caixa de e-mail controla a conta.
