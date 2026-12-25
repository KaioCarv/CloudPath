#!/usr/bin/env bash
# Prova que o backup pode ser restaurado (RNF09): faz um backup do ambiente ativo, restaura em um banco à parte e compara
# estrutura e conteúdo. Uso: scripts/ensaiar-restauracao.sh. Não altera o ambiente e apaga só o que ele mesmo criou.
set -euo pipefail

aqui=$(dirname "$0")
ensaio=cloudpath-ensaio
trabalho=$(mktemp -d)

no_ensaio() {
  COMPOSE_PROJECT_NAME=$ensaio CLOUDPATH_PORTA_BANCO=0 "$@"
}

if [ -n "$(docker ps -aq --filter "label=com.docker.compose.project=$ensaio")" ] ||
  [ -n "$(docker volume ls -q --filter "label=com.docker.compose.project=$ensaio")" ]; then
  echo "Já existe um ambiente $ensaio. Confira-o e remova-o antes de repetir o ensaio." >&2
  exit 1
fi
encerrar() {
  local codigo=$?
  no_ensaio docker compose down --volumes --rmi local > /dev/null 2>&1 || echo "Remova à mão o ambiente $ensaio." >&2
  rm -rf "$trabalho"
  exit "$codigo"
}
trap encerrar EXIT
trap 'exit 130' INT TERM

# Definições de tabelas, políticas, funções, gatilhos e permissões, e o resumo de todas as linhas de cada tabela. Ao
# recriar um CHECK com lista de valores, o PostgreSQL muda só a posição da conversão de tipo: o sed uniformiza as duas.
retrato() {
  docker compose exec -T banco pg_dump --username postgres --schema-only cloudpath < /dev/null |
    grep -vE '^\\(un)?restrict ' |
    sed -E "s/\('([A-Z_]+)'::character varying\)::text/'\1'::character varying/g; s/\(ARRAY\[([^]]*)\]\)::text\[\]/ARRAY[\1]/g"
  docker compose exec -T banco psql --username postgres --dbname cloudpath --tuples-only --no-align \
    --set ON_ERROR_STOP=1 << 'SQL'
select format('select %L, count(*), md5(coalesce(string_agg(t::text, '','' order by t::text), '''')) from public.%I t',
              relname, relname)
  from pg_class where relnamespace = 'public'::regnamespace and relkind = 'r' order by relname
\gexec
SQL
}

arquivo=$("$aqui/backup.sh" "$trabalho" | head -n 1)
retrato > "$trabalho/origem"
no_ensaio "$aqui/restaurar.sh" "$arquivo"
no_ensaio retrato > "$trabalho/restaurado"

if ! diff "$trabalho/origem" "$trabalho/restaurado" > "$trabalho/diferencas"; then
  echo 'O banco restaurado difere da origem. Se o sistema estava em uso, repita com ele parado:' >&2
  head -n 40 "$trabalho/diferencas" >&2
  exit 1
fi
grep -E '^[a-z_]+\|[0-9]+\|[0-9a-f]{32}$' "$trabalho/restaurado" | cut -d'|' -f1,2 | column -t -s'|'
echo "Ensaio concluído: estrutura e conteúdo idênticos em $(grep -cE '\|[0-9a-f]{32}$' "$trabalho/restaurado") tabelas."
