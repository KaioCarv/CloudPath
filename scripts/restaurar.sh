#!/bin/sh
# Restaura um backup em um banco recém-criado e vazio (RNF09). Uso: scripts/restaurar.sh <arquivo.dump>
# Não apaga nem substitui nada: recusa um banco que já tenha tabelas. Procedimento em docs/operations/BACKUP.md.
set -eu

arquivo=${1:?Informe o arquivo de backup}
if [ ! -f "$arquivo.sha256" ]; then
  echo "Falta $arquivo.sha256, que comprova a integridade do backup." >&2
  exit 1
fi
(cd "$(dirname "$arquivo")" && sha256sum --check --quiet "$(basename "$arquivo").sha256")

# Só o banco: a API criaria o esquema antes da restauração. Os papéis vêm de infra/postgres/01-papeis.sh.
docker compose up -d --wait banco
tabelas=$(docker compose exec -T banco psql --username postgres --dbname cloudpath --tuples-only --no-align \
  --command "select count(*) from pg_class where relnamespace = 'public'::regnamespace")
if [ "$tabelas" != 0 ]; then
  echo "O banco de destino não está vazio. Nada foi alterado." >&2
  exit 1
fi
docker compose exec -T banco pg_restore --username postgres --dbname cloudpath \
  --exit-on-error --single-transaction < "$arquivo"
echo 'Restauração concluída. Suba a aplicação com: docker compose up -d --wait'
