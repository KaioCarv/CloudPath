# Funções dos scripts de backup. Não é executado sozinho.
umask 077

falhar() {
  echo "$1" >&2
  exit 1
}

tarefas_ao_sair=()
ao_sair() {
  tarefas_ao_sair+=("$1")
}
encerrar() {
  local codigo=$? tarefa
  set +e
  for tarefa in "${tarefas_ao_sair[@]}"; do eval "$tarefa"; done
  exit "$codigo"
}
trap encerrar EXIT
trap 'exit 130' INT TERM

# Valor do ambiente ou do arquivo .env, com as mesmas regras do Compose, inclusive COMPOSE_ENV_FILES.
configuracao() {
  docker compose config --environment | sed -n "s/^$1=//p"
}

command -v gpg > /dev/null || falhar 'Falta o gpg. No Windows, ele vem com o Git: use o Git Bash.'
senha_backup=$(configuracao CLOUDPATH_BACKUP_SENHA)
if ((${#senha_backup} < 20)); then
  falhar 'Defina CLOUDPATH_BACKUP_SENHA no .env, com ao menos 20 caracteres. Sem ela, o backup não pode ser restaurado.'
fi

# Diretório próprio e descartável: não lê nem altera as chaves e a configuração do gpg de quem executa.
GNUPGHOME=$(mktemp -d)
export GNUPGHOME
ao_sair 'gpgconf --kill gpg-agent; rm -rf "$GNUPGHOME"'

# A senha chega por um descritor de arquivo: não aparece em argumentos, no disco nem em mensagens.
gpg_com_senha() {
  gpg --batch --quiet --no-options --no-symkey-cache --pinentry-mode loopback --passphrase-fd 3 "$@" \
    3< <(printf '%s' "$senha_backup")
}
cifrar() {
  gpg_com_senha --symmetric --cipher-algo AES256 --s2k-digest-algo SHA512 --s2k-count 65011712 --compress-algo none
}
decifrar() {
  gpg_com_senha --decrypt "$1"
}

# No Linux e no macOS, o umask já basta. No Windows, o arquivo herdaria as permissões da pasta.
restringir() {
  if command -v icacls > /dev/null; then
    MSYS_NO_PATHCONV=1 icacls "$(cygpath -w "$1")" /inheritance:r /grant:r "$USERDOMAIN\\$USERNAME:F" > /dev/null
  fi
}
