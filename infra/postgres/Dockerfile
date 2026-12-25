FROM postgres:18-alpine
# O gosu, compilado com uma versão antiga do Go, traz vulnerabilidades críticas (ADR 0012). Ele só serve para trocar de
# usuário quando o contêiner inicia como root, o que não ocorre aqui.
RUN apk upgrade --no-cache && rm /usr/local/bin/gosu
USER postgres
