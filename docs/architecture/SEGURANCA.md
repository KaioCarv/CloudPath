# Segurança

Estado: incremento 1. O checklist ASVS completo e o ZAP pertencem ao I7.

| Ameaça | Controle | Evidência |
|---|---|---|
| Acesso a dados de outra organização | RLS, FK composta, 404 idêntico ao de inexistente | `EsquemaTest`, `AutorizacaoRotasTest`, E2E T10 |
| Rota nova sem permissão | Teste que compara todas as rotas à matriz declarada | `AutorizacaoRotasTest` |
| Adivinhação de senha | Limites por conta e origem (5), conta (20) e origem (50) em 15 min | T14, `LimitadorLoginTest` |
| Descoberta de contas | Mesma resposta e mesmo cálculo de hash | `recusasSaoIndistinguiveis` (conteúdo; o tempo não foi medido) |
| Roubo de token | `HttpOnly`, `Secure`, `Strict`; só hash no banco; detecção de reuso após 10 s | `AutenticacaoTest` |
| CSRF | Token em toda escrita, inclusive login | `escritaSemCsrfERejeitada` |
| XSS | CSP sem `unsafe-inline`, React, cookies ilegíveis ao script | E2E |
| Alteração da auditoria | Trigger e privilégio | `auditoriaAceitaSomenteInsercao` |
| Vazamento em erro ou log | RFC 9457 sem detalhes; auditoria só com identificadores | `SegurancaWebTest`, `TratadorErrosTest` |
| Dependência vulnerável | Trivy, CodeQL, gitleaks e Dependabot | `RESULTADOS.md` |

## Riscos conhecidos

- **Bloqueio de conta alheia:** 20 falhas bloqueiam a conta por até 15 minutos, inclusive para a pessoa legítima. É o custo de conter ataques distribuídos.
- **Limite em memória:** reiniciar a API zera as contagens.
- **Bloqueio de e-mail inexistente** vai para o log, sem auditoria, pois não há organização a que associar.
- **Credencial do dono do banco** fica no ambiente da API, para o Flyway. Em produção, as migrations devem rodar à parte.
- **ESLint 9** não recebe mais correções. Depende do suporte de `eslint-plugin-jsx-a11y` ao ESLint 10. É ferramenta de desenvolvimento e não vai para a aplicação.
