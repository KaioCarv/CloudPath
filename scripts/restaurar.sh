#!/usr/bin/env bash
# Restaura um backup cifrado em um banco recém-criado e vazio (RNF09). Uso: scripts/restaurar.sh <arquivo.dump.gpg>
# Não apaga nem substitui nada: recusa um banco que já tenha tabelas. Procedimento em docs/operations/BACKUP.md.
set -euo pipefail
. "$(dirname "$0")/backup-comum.sh"

arquivo=${1:?Informe o arquivo de backup}
# Antes de tocar no banco: a cifra autenticada só acusa alteração no fim da leitura.
decifrar "$arquivo" > /dev/null || falhar 'O backup está danificado ou a senha é outra. Nada foi alterado.'

# Só o banco: a API criaria o esquema antes da restauração. Se ele já existir, não é recriado. Os papéis vêm de
# infra/postgres/01-papeis.sh.
docker compose up -d --no-recreate --wait banco
tabelas=$(docker compose exec -T banco psql --username postgres --dbname cloudpath --tuples-only --no-align \
  --command "select count(*) from pg_class where relnamespace = 'public'::regnamespace" < /dev/null)
if [ "$tabelas" != 0 ]; then
  falhar 'O banco de destino não está vazio. Nada foi alterado.'
fi
decifrar "$arquivo" | docker compose exec -T banco pg_restore --username postgres --dbname cloudpath \
  --exit-on-error --single-transaction
echo 'Restauração concluída. Suba a aplicação com: docker compose up -d --wait'
