# CloudPath

Ferramenta de apoio à decisão para migração de sistemas legados à nuvem. É o artefato do TCC de Kaio Sena e Claudio Coelho da Silva Junior, Sistemas de Informação, UNIRIO.

O CloudPath recomenda uma estratégia por meio de uma árvore de decisão determinística e rastreável. Ele não executa migrações nem substitui a revisão de especialistas.

## Estado atual

**Incremento 1 de 7 do MVP.** Funciona: login, sessão, perfis, isolamento entre organizações, consulta de usuários e auditoria. **Ainda não existem** inventário, árvore de decisão nem avaliações. Veja o [plano](docs/PLANO.md) e a [matriz de requisitos](docs/specification/RASTREABILIDADE.md).

## Executar

Pré-requisito: Docker com Compose.

1. Copie `.env.example` para `.env` e preencha as quatro senhas. O arquivo sugere um comando para gerá-las.
2. Execute `docker compose up --build -d --wait`.
3. Abra <http://localhost:8080> no Chrome, Edge ou Firefox.

Para parar: `docker compose down`. Os dados permanecem no volume `cloudpath_dados`.

### Contas de demonstração

São sintéticas e existem só no perfil `dev`. A senha de todas é o valor de `CLOUDPATH_SEED_SENHA` no `.env`.

| Organização fictícia | Contas |
|---|---|
| Aurora | `administrador@aurora.test`, `analista@aurora.test`, `gestor@aurora.test`, `pesquisador@aurora.test` |
| Boreal | `administrador@boreal.test`, `analista@boreal.test`, `gestor@boreal.test`, `pesquisador@boreal.test` |

Só administradores acessam a lista de usuários. Os demais perfis veem, por enquanto, apenas a própria conta.

## Desenvolver

Requer também Java 21 e Node 22.22 ou superior.

| Objetivo | Diretório | Comando |
|---|---|---|
| Testes do backend, com PostgreSQL em contêiner | `backend/` | `./mvnw verify` |
| Formato, lint, tipos, testes e build | `frontend/` | `npm ci` e `npm run verificar` |
| Interface com recarga, usando a API do Compose | `frontend/` | `npm run dev` |
| Testes no navegador, com o Compose ativo | `frontend/` | `npx playwright install chromium` e `npm run e2e` |

## Documentação

- [Arquitetura](docs/architecture/ARQUITETURA.md), [dados](docs/architecture/DADOS.md) e [segurança](docs/architecture/SEGURANCA.md)
- [Decisões](docs/decisions/)
- [Contrato OpenAPI](docs/api/openapi.json) e [erros](docs/api/ERROS.md)
- [Design system](docs/design-system/DESIGN_SYSTEM.md)
- [Plano de testes](docs/testing/PLANO_DE_TESTES.md) e [resultados](docs/testing/RESULTADOS.md)

## Problemas comuns

| Sintoma | Causa e solução |
|---|---|
| `Copie .env.example para .env` | O `.env` não existe ou está incompleto |
| Porta ocupada | Altere `CLOUDPATH_PORTA` ou `CLOUDPATH_PORTA_BANCO` no `.env` |
| Backend não conecta após mudar uma senha do banco | As senhas são gravadas na criação do volume. Restaure a anterior. Recriar com `docker compose down -v` **apaga os dados** |
| Contas de demonstração não aparecem | `CLOUDPATH_SEED_SENHA` tem menos de 12 caracteres |
| Login não se mantém no Safari | O navegador pode recusar cookies `Secure` em HTTP local |

## Limitações

- O Compose é só para uso local: não há TLS nem configuração de produção.
- O limite de tentativas de login fica em memória, para uma única instância.
- Sessões expiradas ainda não são removidas do banco (decisão D10, retenção).
