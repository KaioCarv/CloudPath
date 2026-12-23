# Segurança

- Segredos só em variáveis de ambiente. `.env` não é versionado.
- Não registrar senha, token, cookie, e-mail ou texto livre do usuário em log ou auditoria.
- Rota nova exige teste de 401, 403 e acesso cruzado (404).
- Não desativar teste, validação ou scanner para obter sucesso. Exceção exige registro com motivo.
