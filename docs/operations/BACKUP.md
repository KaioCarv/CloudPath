# Backup e restauração

Os scripts usam o Compose e são para shell POSIX. No Windows, use o Git Bash, na raiz do projeto.

## Fazer backup

```sh
scripts/backup.sh            # grava em backups/, que não é versionado
```

Pode ser feito com o sistema em uso. São gerados o arquivo `.dump` e o `.sha256`, que comprova a integridade.

O arquivo contém nomes, e-mails, hashes de senha e textos digitados. Guarde-o cifrado, com acesso restrito e fora da máquina do banco. Não há agendamento nem prazo de guarda definidos: cabem a quem operar o ambiente.

As senhas do `.env` não vão no backup. Guarde-as em um cofre de senhas.

## Restaurar

O script só aceita um banco vazio e nunca apaga o existente. Para restaurar ao lado do ambiente atual, use outro nome de projeto e outras portas em um `.env` à parte:

```sh
export COMPOSE_PROJECT_NAME=cloudpath-restaurado COMPOSE_ENV_FILES=restauracao.env
scripts/restaurar.sh backups/cloudpath-AAAAMMDDTHHMMSSZ.dump
docker compose up -d --build --wait
```

Depois de restaurar:

1. Entre com uma conta existente e abra uma avaliação concluída e seu relatório.
2. Confira as contagens principais com o ambiente de origem, se ele ainda existir.
3. Lembre que sessões, permissões e exclusões voltam ao estado do backup. Reaplique desativações de usuários feitas depois dele.
4. A limpeza por retenção roda sozinha cerca de um minuto após a API iniciar, se já passou das 3h.

A versão da aplicação deve ser igual ou posterior à do backup. As migrations que faltarem são aplicadas ao iniciar.

## Ensaio realizado

Em 2026-12-24, com dados sintéticos. Resultado em [RESULTADOS.md](../testing/RESULTADOS.md#incremento-7-2026-12-24).

## Publicar atrás de HTTPS

O Compose é só para uso local. Em produção, um proxy com TLS 1.2 ou superior deve ficar à frente do `frontend`, e a porta deste não pode ser acessível por fora dele. O proxy precisa enviar `X-Forwarded-Proto: https`, que ativa o HSTS.

O `frontend` usa o endereço de quem se conecta a ele como origem do cliente. Atrás de outro proxy, todos parecerão ter a mesma origem, e o limite de 50 falhas de login por origem valerá para todos juntos. Antes de publicar, configure `set_real_ip_from` e `real_ip_header` no nginx com o endereço desse proxy, e só dele.
