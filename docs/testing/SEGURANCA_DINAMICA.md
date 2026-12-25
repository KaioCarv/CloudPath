# Varredura dinâmica com o ZAP (RNF13, RNF14)

ZAP 2.17.1, em 2026-12-24, sobre stacks isoladas com dados sintéticos.

| Varredura | Alcance | Resultado |
|---|---|---|
| Baseline (passiva) | Interface e rotas públicas, 19 URLs | 0 alertas altos ou médios. Depois das correções, só os alertas analisados abaixo |
| API (ativa), autenticada com três perfis | 45 URLs importadas do contrato OpenAPI, com IDs reais; cerca de 12 mil requisições | 0 alertas altos ou médios; 118 regras sem alerta |

A varredura ativa não incluiu `logout` e `refresh`, que encerrariam a própria sessão do teste. Ela foi feita **antes** das correções e não foi repetida; as correções têm testes próprios.

## Defeitos encontrados e corrigidos

1. **HTTP 500 em consulta com parâmetro sem nome**, como `?=`. Agora é 400. Teste: `ServidorHttpTest`.
2. **E-mail aceito no cadastro e recusado no envio**, como `a@exemplo.test'`. O convite nunca chegaria. Teste: `GestaoUsuariosTest`.
3. **Cabeçalhos ausentes:** `Cross-Origin-Opener-Policy`, `Cross-Origin-Embedder-Policy` e `Cross-Origin-Resource-Policy`.

## Alertas analisados e aceitos

Registrados em `infra/zap/baseline.conf`. Qualquer outro alerta reprova o CI.

| Regra | Motivo |
|---|---|
| 10010, cookie sem `HttpOnly` | É o `__Host-XSRF-TOKEN`, que a interface precisa ler. Os de sessão têm `HttpOnly`, verificado em `AutenticacaoTest` |
| 10027, comentários suspeitos | Palavras comuns dentro das bibliotecas minificadas |
| 10049, conteúdo não armazenável | É o comportamento desejado na API |
| 10063, `Permissions-Policy` ausente | O alerta é sobre um arquivo de script; as páginas têm o cabeçalho |
| 10109 e 10112 | Informativos: a interface é uma SPA e usa cookies de sessão |

O passo do CI foi validado com o actionlint e executado localmente com o mesmo comando e a mesma imagem. No GitHub, passou em 2026-12-24, na [execução do commit `7a58a64`](https://github.com/KaioCarv/CloudPath/actions/runs/51683022662).
