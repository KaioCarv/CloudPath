# Teste de carga (RNF04)

**Critério:** p95 de até 2 s nas operações comuns, com 20 usuários simultâneos.

**Resultado em 2026-12-24: atendido.** p95 de 37 ms no uso normal e de 100 ms sem pausa entre as telas.

## Ambiente

| Item | Valor |
|---|---|
| Máquina | Intel Core i5-11400H (12 threads), 24 GB de RAM, Windows 11 |
| Docker Desktop | 12 CPUs e 11,6 GB para a máquina virtual, sem limite por contêiner |
| O que mais estava ativo | Uma segunda stack do CloudPath, ociosa |
| Gerador de carga | k6 2.4.0, em contêiner na mesma máquina e na rede do Compose |
| Dados | 1.000 sistemas, 3.000 tecnologias, 1.992 dependências, 1.000 avaliações concluídas e 50.000 registros de auditoria, sintéticos |

Como cliente e servidor dividem a máquina, a rede entre eles não foi medida.

## Cenário

Vinte contas de analista. Cada uma consulta a lista, busca e abre um sistema, cadastra outro, altera, inclui uma tecnologia, avalia (três critérios), conclui e abre o relatório. Toda resposta precisa ter o status esperado, ou a medição é interrompida.

## Medições

Tempos em milissegundos, medidos no cliente.

| | Uso normal, pausa média de 1 s, 2 min | Sem pausa, 40 s |
|---|---|---|
| Requisições comuns | 4.760 | 18.900 |
| Mediana | 13 | 32 |
| **p95** | **37** | **100** |
| p99 | 51 | 146 |
| Máximo | 166 | 270 |
| Maior p95 entre as operações | 58, listar sistemas | 123, listar sistemas |
| Vazão | 37 req/s | 462 req/s |
| Respostas incorretas | 0 | 0 |

O login é medido à parte, porque o custo do hash da senha é proposital: com 20 logins ao mesmo tempo, p95 de 487 ms com a API aquecida e de 1.291 ms logo após iniciar.

## Limites do resultado

- Logo após iniciar a API, as primeiras 20 listagens simultâneas levaram até 1,4 s. A medição acima começou com a API aquecida.
- No E2E, uma criação de avaliação demorou cerca de 8 s uma vez. Não voltou a ocorrer em mais de 25 mil requisições de carga nem em duas rodadas completas do E2E. O horário gravado mostra que a API recebeu e processou o pedido logo no início; a espera veio depois. Em outros momentos de uso intenso da máquina houve `COMMIT` de 200 a 725 ms, sem nenhuma consulta lenta. Isso aponta para espera de disco no Docker Desktop, mas a causa daquele caso **não foi comprovada**.
- Vale para este computador. Outro servidor exige nova medição.

## Repetir

Use um banco descartável: a massa é gravada no banco. No Git Bash, defina antes `MSYS_NO_PATHCONV=1`.

```sh
docker compose exec -T banco psql -U postgres -d cloudpath -v ON_ERROR_STOP=1 < infra/carga/massa.sql
export CLOUDPATH_SEED_SENHA=...   # a mesma do .env
docker run --rm -i --network cloudpath_default -e CLOUDPATH_SEED_SENHA -e DURACAO=2m grafana/k6:2.4.0 run --quiet - < infra/carga/carga.js
```

`-e PAUSA=0` mede sem pausa.
