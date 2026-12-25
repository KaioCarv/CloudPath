# CloudPath

Ferramenta de apoio à decisão para migração de sistemas legados à nuvem. É o artefato do TCC de Kaio Sena e Claudio Coelho da Silva Junior, Sistemas de Informação, UNIRIO.

O CloudPath recomenda uma estratégia por meio de uma árvore de decisão determinística e rastreável. Ele não executa migrações nem substitui a revisão de especialistas.

## Estado atual

**MVP implementado (7 de 7 incrementos), aguardando o aceite dos autores.** Funciona: login, sessão, perfis, isolamento entre organizações, gestão de usuários, recuperação de senha por e-mail e troca na própria conta, inventário de sistemas com tecnologias e dependências, modelos de decisão versionados, avaliação com questionário adaptativo, recomendação, revisão do gestor, comparação entre avaliações, relatório, auditoria, limpeza diária por prazo de retenção e backup cifrado. **Falta** a avaliação heurística, que cabe aos autores. Veja o [plano](docs/PLANO.md) e a [matriz de requisitos](docs/specification/RASTREABILIDADE.md).

## Executar

Pré-requisito: Docker com Compose.

1. Copie `.env.example` para `.env` e preencha as senhas. O arquivo sugere um comando para gerá-las.
2. Execute `docker compose up --build -d --wait`.
3. Abra <http://localhost:8080> no Chrome, Edge ou Firefox.

Os e-mails do ambiente local não saem da máquina: ficam em <http://localhost:8025> (Mailpit).

Para parar: `docker compose down`. Os dados permanecem no volume `cloudpath_dados`.

### Contas de demonstração

São sintéticas e existem só no perfil `dev`. A senha de todas é o valor de `CLOUDPATH_SEED_SENHA` no `.env`.

| Organização fictícia | Contas |
|---|---|
| Aurora | `administrador@aurora.test`, `analista@aurora.test`, `gestor@aurora.test`, `pesquisador@aurora.test` |
| Boreal | `administrador@boreal.test`, `analista@boreal.test`, `gestor@boreal.test`, `pesquisador@boreal.test` |

Só administradores gerenciam usuários. Ao criar um, abra o convite no Mailpit para definir a senha. Analistas cadastram o inventário e avaliam os sistemas; administradores e gestores consultam. Só o autor de uma avaliação a responde e conclui. O gestor confirma a recomendação ou diverge dela, desde que não seja o autor. Aprovar registra uma decisão: nada é migrado nem desativado. Os três veem os modelos de decisão publicados; só o administrador cria versões. O pesquisador vê, por enquanto, apenas a própria conta. Os sistemas de exemplo são fictícios.

## Desenvolver

Requer também Java 21 e Node 22.22 ou superior.

| Objetivo | Diretório | Comando |
|---|---|---|
| Testes do backend, com PostgreSQL em contêiner | `backend/` | `./mvnw verify` |
| Formato, lint, tipos, testes e build | `frontend/` | `npm ci` e `npm run verificar` |
| Interface com recarga, usando a API do Compose | `frontend/` | `npm run dev` |
| Testes no navegador, com o Compose ativo | `frontend/` | `npx playwright install chromium` e `npm run e2e` |

## Configurar o envio de e-mail

O Compose já aponta para o Mailpit. Em outro ambiente, defina na API:

| Variável | Conteúdo |
|---|---|
| `CLOUDPATH_SMTP_HOST` | Servidor SMTP. Obrigatória |
| `CLOUDPATH_SMTP_PORTA` | Padrão: 587 |
| `CLOUDPATH_SMTP_USUARIO`, `CLOUDPATH_SMTP_SENHA` | Credenciais, se o servidor exigir |
| `CLOUDPATH_SMTP_EXIGIR_TLS` | Padrão: `true` (STARTTLS). Use `false` só com servidor local |
| `CLOUDPATH_EMAIL_REMETENTE` | Ex.: `CloudPath <nao-responda@exemplo.org>`. Obrigatória |
| `CLOUDPATH_URL_PUBLICA` | Endereço da interface, usado nos links. Obrigatória |

## Retenção de dados

Uma vez por dia, a partir das 3h de Brasília, a API apaga o que venceu e registra o que fez em `execucao_retencao`. Se estava desligada, limpa cerca de um minuto depois de iniciar. Sistemas com avaliação nunca são apagados. Regras no [ADR 0010](docs/decisions/0010-retencao-e-limpeza.md).

| Variável | Padrão | Mínimo |
|---|---|---|
| `CLOUDPATH_RETENCAO_AUDITORIA_DIAS` | 365 | 30 |
| `CLOUDPATH_RETENCAO_SESSAO_DIAS` | 30, após expirar ou ser revogada | 1 |
| `CLOUDPATH_RETENCAO_SISTEMA_DIAS` | 90, após a exclusão | 7 |
| `CLOUDPATH_RETENCAO_LINK_SENHA_DIAS` | 30, após o vencimento do link | 1 |
| `CLOUDPATH_RETENCAO_HORARIO` | `03:00` | n/a |
| `CLOUDPATH_RETENCAO_HABILITADA` | `true` | n/a |

## Fazer backup

Defina `CLOUDPATH_BACKUP_SENHA` no `.env`, com ao menos 20 caracteres, e guarde uma cópia em um cofre de senhas. Na raiz, em Git Bash ou outro `bash`:

```sh
scripts/backup.sh
```

O arquivo é cifrado e guardado por até 90 dias. Restauração e testes em [backup](docs/operations/BACKUP.md).

## Documentação

- [Arquitetura](docs/architecture/ARQUITETURA.md), [dados](docs/architecture/DADOS.md) e [segurança](docs/architecture/SEGURANCA.md)
- [Decisões](docs/decisions/)
- [Contrato OpenAPI](docs/api/openapi.json) e [erros](docs/api/ERROS.md)
- [Design system](docs/design-system/DESIGN_SYSTEM.md)
- [QA1: fidelidade ao estudo de origem](docs/research/QA1_FIDELIDADE.md)
- [Backup e restauração](docs/operations/BACKUP.md)
- [Plano de testes](docs/testing/PLANO_DE_TESTES.md), [resultados](docs/testing/RESULTADOS.md), [carga](docs/testing/CARGA.md), [ZAP](docs/testing/SEGURANCA_DINAMICA.md), [ASVS](docs/testing/ASVS.md) e [avaliação heurística](docs/testing/AVALIACAO_HEURISTICA.md)

## Problemas comuns

| Sintoma | Causa e solução |
|---|---|
| `Copie .env.example para .env` | O `.env` não existe ou está incompleto |
| Porta ocupada | Altere `CLOUDPATH_PORTA`, `CLOUDPATH_PORTA_BANCO` ou `CLOUDPATH_PORTA_EMAIL` no `.env` |
| Backend não conecta após mudar uma senha do banco | As senhas são gravadas na criação do volume. Restaure a anterior. Recriar com `docker compose down -v` **apaga os dados** |
| Contas de demonstração não aparecem | `CLOUDPATH_SEED_SENHA` tem menos de 12 caracteres |
| Vitest falha com `failed to find the current suite` no Windows | O terminal abriu a pasta com a unidade em minúscula (`c:\`). Execute `cd C:\dev\cloudpath\frontend`, com maiúscula |
| Login não se mantém no Safari | O navegador pode recusar cookies `Secure` em HTTP local |

## Limitações

- O Compose é só para uso local: não há TLS nem configuração de produção.
- Os limites de login e de pedidos de senha ficam em memória, para uma única instância.
- O backup não é agendado. O descarte após 90 dias ocorre quando o script roda.
- A auditoria é gravada, mas ainda não tem tela de consulta.
