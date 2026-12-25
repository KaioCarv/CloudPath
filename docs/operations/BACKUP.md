# Backup e restauração

Os scripts usam `bash`, `gpg` e o Compose. Execute-os na raiz do projeto. No Windows, use o Git Bash, que já traz os dois primeiros. Decisões no [ADR 0011](../decisions/0011-backup-cifrado.md).

## Preparar

Defina no `.env` a senha que cifra os backups, com ao menos 20 caracteres:

```sh
CLOUDPATH_BACKUP_SENHA=...
```

**Guarde uma cópia dela em um cofre de senhas, fora desta máquina.** Sem ela, nenhum backup pode ser restaurado. As demais senhas do `.env` também não vão no backup.

## Fazer backup

```sh
scripts/backup.sh            # grava em backups/, que não é versionado
```

Pode ser feito com o sistema em uso. O script:

1. cifra os dados à medida que saem do banco, sem gravá-los em claro;
2. decifra e lê o arquivo inteiro, para confirmar que está íntegro;
3. apaga da mesma pasta os backups com mais de 90 dias. Para um prazo menor, defina `CLOUDPATH_BACKUP_DIAS`.

Só quem executou o script consegue ler o arquivo. Guarde uma cópia fora da máquina do banco, também com acesso restrito, e descarte-a no mesmo prazo: o script só apaga o que está na pasta dele.

Não há agendamento. Em um ambiente com dados reais, programe uma execução diária. Exemplo para o `cron`:

```
0 4 * * * cd /caminho/do/cloudpath && scripts/backup.sh >> /var/log/cloudpath-backup.log 2>&1
```

## Restaurar

O script confere o backup antes de tudo, só aceita um banco vazio e nunca apaga o existente. Para restaurar ao lado do ambiente atual, use outro nome de projeto e outras portas em um `.env` à parte, com a mesma `CLOUDPATH_BACKUP_SENHA`:

```sh
export COMPOSE_PROJECT_NAME=cloudpath-restaurado COMPOSE_ENV_FILES=restauracao.env
scripts/restaurar.sh backups/cloudpath-AAAAMMDDTHHMMSSZ.dump.gpg
docker compose up -d --build --wait
```

Depois de restaurar:

1. Entre com uma conta existente e abra uma avaliação concluída e seu relatório.
2. Confira as contagens principais com o ambiente de origem, se ele ainda existir.
3. Lembre que sessões, senhas, permissões e exclusões voltam ao estado do backup. Reaplique desativações de usuários feitas depois dele.
4. A limpeza por retenção roda sozinha cerca de um minuto após a API iniciar, se já passou das 3h.

A versão da aplicação deve ser igual ou posterior à do backup. As migrations que faltarem são aplicadas ao iniciar.

## Testar a restauração

```sh
scripts/ensaiar-restauracao.sh   # faz um backup, restaura em um banco à parte e compara com a origem
scripts/testar-backup.sh         # prova que senha ausente, arquivo alterado e banco em uso são recusados
```

Os dois precisam do ambiente ativo, não o alteram e apagam só o que criaram. O primeiro compara estrutura, permissões e conteúdo; se alguém usar o sistema durante o ensaio, haverá diferença. Os dois rodam no CI a cada push. Em um ambiente com dados reais, faça o ensaio ao menos uma vez por mês e depois de mudar a versão do PostgreSQL.

Execuções registradas em [RESULTADOS.md](../testing/RESULTADOS.md).

## Publicar atrás de HTTPS

O Compose é só para uso local. Em produção, um proxy com TLS 1.2 ou superior deve ficar à frente do `frontend`, e a porta deste não pode ser acessível por fora dele. O proxy precisa enviar `X-Forwarded-Proto: https`, que ativa o HSTS.

O `frontend` usa o endereço de quem se conecta a ele como origem do cliente. Atrás de outro proxy, todos parecerão ter a mesma origem, e o limite de 50 falhas de login por origem valerá para todos juntos. Antes de publicar, configure `set_real_ip_from` e `real_ip_header` no nginx com o endereço desse proxy, e só dele.
