#!/usr/bin/env bash
# Backup lógico e cifrado do banco (RNF09, ADR 0011). Uso: scripts/backup.sh [diretório]
# Exige gpg e CLOUDPATH_BACKUP_SENHA, no ambiente ou no .env. Procedimento em docs/operations/BACKUP.md.
set -euo pipefail
. "$(dirname "$0")/backup-comum.sh"

dias=$(configuracao CLOUDPATH_BACKUP_DIAS)
dias=${dias:-90}
if ! [[ $dias =~ ^[1-9][0-9]?$ ]] || ((dias > 90)); then
  falhar 'CLOUDPATH_BACKUP_DIAS deve estar entre 1 e 90.'
fi

destino=${1:-$(dirname "$0")/../backups}
mkdir -p "$destino"
arquivo="$destino/cloudpath-$(date -u +%Y%m%dT%H%M%SZ).dump.gpg"
parcial="$arquivo.parcial"
ao_sair 'rm -f "$parcial"'
: > "$parcial"
restringir "$parcial"

# O conteúdo sai do banco já para a cifra: nunca fica em claro no disco. O superusuário é necessário porque, com RLS
# forçado, os papéis da aplicação só enxergam uma organização por vez.
docker compose exec -T banco pg_dump --username postgres --format custom cloudpath < /dev/null | cifrar > "$parcial"
# Lê o arquivo inteiro: decifra, confere a integridade e percorre todos os dados do backup.
decifrar "$parcial" | docker compose exec -T banco pg_restore --file - > /dev/null
mv "$parcial" "$arquivo"
echo "$arquivo"

# Só depois de um backup novo e conferido. A idade vem do nome, porque a data do arquivo muda ao copiá-lo.
limite="cloudpath-$(date -u -d "-$dias days" +%Y%m%dT%H%M%SZ).dump.gpg"
for antigo in "$destino"/cloudpath-*.dump.gpg; do
  nome=$(basename "$antigo")
  if [[ $nome =~ ^cloudpath-[0-9]{8}T[0-9]{6}Z\.dump\.gpg$ && $nome < $limite ]]; then
    rm -f "$antigo"
    echo "Descartado, com mais de $dias dias: $nome" >&2
  fi
done
