---
name: cloudpath-security
description: Revisa e implementa autenticação, perfis, isolamento e proteção de dados no CloudPath. Use ao mexer em sessão, permissão, endpoint, dado pessoal ou configuração exposta.
---
# Segurança

1. Liste ativos, atores, entradas e o que pode dar errado, na proporção da mudança.
2. Verifique: autenticação, perfil, organização, regra de negócio, validação, limite e auditoria.
3. Escreva os cenários negativos antes da correção.
4. Confira os casos que RLS não resolve sozinha: funções `SECURITY DEFINER`, tarefas agendadas, caches e mensagens de erro que revelem existência.
5. Execute os testes e os scanners descritos em `docs/testing/PLANO_DE_TESTES.md`.

**Referências:** RNF01, 02, 03, 10, 13, 14, 15; ADRs 0003 a 0005; `docs/architecture/SEGURANCA.md`.

**Checklist:** 401, 403 e 404 testados; nada sensível em log; segredo fora do repositório; exceção de scanner justificada.

**Resultado:** ameaças consideradas, testes, correções e riscos restantes.
