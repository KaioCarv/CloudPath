#!/usr/bin/env bash
# Testa as proteções dos scripts de backup com o ambiente ativo (RNF09). Uso: scripts/testar-backup.sh
# Trabalha em um diretório temporário e não altera o ambiente nem backups/.
set -euo pipefail

aqui=$(dirname "$0")
t=$(mktemp -d)
trap 'rm -rf "$t"' EXIT
falhas=0

conferir() {
  local descricao=$1
  shift
  if "$@"; then echo "ok     $descricao"; else
    echo "FALHA  $descricao"
    falhas=$((falhas + 1))
  fi
}
# O comando deve falhar e explicar o motivo.
recusa() {
  local motivo=$1
  shift
  ! "$@" > "$t/saida" 2>&1 && grep -q "$motivo" "$t/saida"
}
vazio() { [ -z "$(ls -A "$1")" ]; }
nome() { echo "cloudpath-$(date -u -d "-$1" +%Y%m%dT%H%M%SZ).dump.gpg"; }
restaurar_a_parte() { env COMPOSE_PROJECT_NAME=cloudpath-teste-backup CLOUDPATH_PORTA_BANCO=0 "$@"; }

mkdir "$t/vazio" "$t/b"
conferir 'sem senha, não há backup' recusa 'CLOUDPATH_BACKUP_SENHA' \
  env CLOUDPATH_BACKUP_SENHA= "$aqui/backup.sh" "$t/vazio"
conferir 'senha curta é recusada' recusa 'ao menos 20' \
  env CLOUDPATH_BACKUP_SENHA=curta "$aqui/backup.sh" "$t/vazio"
conferir 'guarda acima de 90 dias é recusada' recusa 'entre 1 e 90' \
  env CLOUDPATH_BACKUP_DIAS=91 "$aqui/backup.sh" "$t/vazio"

vencido=$(nome '91 days')
no_prazo=$(nome '89 days')
touch "$t/b/$vencido" "$t/b/$no_prazo" "$t/b/cloudpath-antigo.dump.gpg" "$t/b/outro-20200101T000000Z.dump.gpg"
conferir 'backup que falha não descarta os antigos' recusa '' \
  env COMPOSE_PROJECT_NAME=cloudpath-inexistente "$aqui/backup.sh" "$t/b"
conferir 'e não deixa arquivo incompleto' test -z "$(find "$t/b" "$t/vazio" -name '*.parcial')"
conferir 'o vencido ainda existe' test -e "$t/b/$vencido"

arquivo=$("$aqui/backup.sh" "$t/b" 2> /dev/null | head -n 1)
conferir 'nenhuma recusa gerou arquivo' vazio "$t/vazio"
conferir 'o backup novo existe' test -s "$arquivo"
conferir 'o vencido foi descartado' test ! -e "$t/b/$vencido"
conferir 'ficam o que está no prazo e os arquivos com outro nome' \
  test -e "$t/b/$no_prazo" -a -e "$t/b/cloudpath-antigo.dump.gpg" -a -e "$t/b/outro-20200101T000000Z.dump.gpg"
legivel() { grep -qaE 'PGDMP|cloudpath_owner|CREATE TABLE|usuario' "$1"; }
conferir 'o conteúdo não aparece em claro' eval '! legivel "$arquivo"'
if command -v icacls > /dev/null; then
  so_quem_criou() { [ "$(MSYS_NO_PATHCONV=1 icacls "$(cygpath -w "$1")" | grep -c ':(')" = 1 ]; }
else
  so_quem_criou() { [ "$(stat -c %a "$1")" = 600 ]; }
fi
conferir 'só quem criou o arquivo tem acesso' so_quem_criou "$arquivo"

meio=$(($(stat -c %s "$arquivo") / 2))
cp "$arquivo" "$t/alterado"
printf 'xxxxxxxx' | dd of="$t/alterado" bs=1 seek="$meio" conv=notrunc status=none
head -c "$meio" "$arquivo" > "$t/truncado"
for caso in alterado truncado; do
  conferir "arquivo $caso é recusado" recusa 'Nada foi alterado' restaurar_a_parte "$aqui/restaurar.sh" "$t/$caso"
done
conferir 'outra senha é recusada' recusa 'Nada foi alterado' \
  restaurar_a_parte CLOUDPATH_BACKUP_SENHA=outra-senha-bem-comprida "$aqui/restaurar.sh" "$arquivo"
conferir 'nenhuma recusa criou um banco' \
  test -z "$(docker ps -aq --filter label=com.docker.compose.project=cloudpath-teste-backup)"
banco=$(docker compose ps -q banco)
# Com a configuração diferente, o Compose recriaria o contêiner se o script não o impedisse.
conferir 'banco em uso não é sobrescrito' recusa 'não está vazio' \
  env CLOUDPATH_PORTA_BANCO=0 "$aqui/restaurar.sh" "$arquivo"
conferir 'nem recriado' test "$(docker compose ps -q banco)" = "$banco"

[ "$falhas" = 0 ] || exit 1
