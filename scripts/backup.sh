#!/bin/sh
# Backup lógico do banco para backups/ (RNF09). Uso: scripts/backup.sh [diretório]
# O arquivo contém dados pessoais e hashes de senha: guarde-o cifrado e com acesso restrito. Procedimento em docs/operations/BACKUP.md.
set -eu
umask 077

destino=${1:-$(dirname "$0")/../backups}
mkdir -p "$destino"
arquivo="$destino/cloudpath-$(date -u +%Y%m%dT%H%M%SZ).dump"
trap 'rm -f "$arquivo.parcial"' EXIT

# O superusuário é necessário: com RLS forçado, os papéis da aplicação só enxergam uma organização por vez.
docker compose exec -T banco pg_dump --username postgres --format custom cloudpath > "$arquivo.parcial"
# Um arquivo truncado não tem índice legível.
docker compose exec -T banco pg_restore --list < "$arquivo.parcial" > /dev/null
mv "$arquivo.parcial" "$arquivo"
(cd "$destino" && sha256sum "$(basename "$arquivo")" > "$(basename "$arquivo").sha256")
echo "$arquivo"
