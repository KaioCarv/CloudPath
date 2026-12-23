#!/bin/sh
# Cria os papéis e o banco do CloudPath (ADR 0003). Executado uma vez, na criação do volume.
set -eu

: "${CLOUDPATH_DB_NOME:?}" "${CLOUDPATH_DB_OWNER_SENHA:?}" "${CLOUDPATH_DB_APP_SENHA:?}"

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres \
  -v banco="$CLOUDPATH_DB_NOME" \
  -v senha_owner="$CLOUDPATH_DB_OWNER_SENHA" \
  -v senha_app="$CLOUDPATH_DB_APP_SENHA" <<'SQL'
create role cloudpath_owner login password :'senha_owner' nosuperuser nocreatedb nocreaterole nobypassrls;
create role cloudpath_app login password :'senha_app' nosuperuser nocreatedb nocreaterole nobypassrls;
create role cloudpath_auth nologin nosuperuser nobypassrls;
-- O dono do esquema pode transferir funções para cloudpath_auth, mas não herda suas permissões.
grant cloudpath_auth to cloudpath_owner with inherit false, set true;
create database :"banco" owner cloudpath_owner;
revoke all on database :"banco" from public;
grant connect on database :"banco" to cloudpath_app;
SQL
