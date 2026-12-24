# ADR 0004: Sessão com tokens opacos

- **Estado:** Aceito em 2026-12-22, com a aprovação do plano
- **Relacionados:** RF01, RNF01, T14; PDF, seções 5 e 12

**Decisão.**

- Acesso de 10 minutos e refresh rotativo, com limite absoluto de 7 dias por família.
- 256 bits aleatórios por token. O banco guarda só o SHA-256.
- Cookies `HttpOnly`, `Secure` e `SameSite=Strict`. O de refresh só é enviado a `/api/auth`.
- Reuso de refresh após 10 segundos do primeiro uso revoga a família e gera auditoria. Dentro desse prazo, emite novo par (ver Revisão).
- Cada requisição consulta sessão, usuário e organização. Logout e desativação valem de imediato.
- CSRF por cookie e cabeçalho (`__Host-XSRF-TOKEN` e `X-XSRF-TOKEN`), inclusive no login.

`Secure` vale também em desenvolvimento: Chrome e Firefox o aceitam em `http://localhost`. Safari pode não aceitar.

**Alternativa.** JWT: exige gestão de chave e, para revogar de imediato, a mesma consulta ao banco.

**Revisão em 2026-12-22, durante o I1.** A versão aprovada revogava a família em qualquer reuso. O E2E com duas abas mostrou a sessão encerrada quando a página é recarregada durante a renovação: o servidor troca o token, o navegador descarta a resposta e reapresenta o antigo (155 ms depois, na ocorrência registrada). A tolerância de 10 segundos (`cloudpath.sessao.tolerancia-reuso`) evita isso. Custo: um token copiado pode ser usado sem detecção nesse intervalo.

**Revisão em 2026-12-23, durante o I2.** Uma renovação recusada não apaga mais os cookies. O E2E mostrou a resposta 401 de uma renovação sem sessão chegando junto com a de um login e removendo os cookies recém-criados. O token recusado já não vale no servidor; mantê-lo no navegador não concede acesso.

**Consequências.** Uma consulta indexada por requisição. O frontend renova uma vez por vez, inclusive entre abas, para não ser confundido com reuso.
