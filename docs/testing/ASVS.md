# Checklist OWASP ASVS 5.0.0

Exigência do RNF01: nível 1 e itens aplicáveis do nível 2. Autoavaliação do projeto em 2026-12-24, feita com apoio do assistente de código, sem auditoria externa. Os números são os do [ASVS 5.0.0](https://github.com/OWASP/ASVS/tree/v5.0.0) (CC BY-SA 4.0); as descrições foram resumidas.

**Situações:** *Atende*, com evidência; *Não se aplica*, porque a função não existe; *Implantação*, depende do ambiente de produção, que não existe; *Pendente*, exige decisão dos autores.

## Nível 1: 70 itens

| Situação | Itens |
|---|---|
| Atende | 44 |
| Não se aplica | 20 |
| Implantação | 3 |
| Pendente | 3 |

### Pendentes

| Item | Exigência | Situação e proposta |
|---|---|---|
| 6.2.3 | A troca de senha pede a senha atual | Não há troca com a sessão aberta. A pessoa usa o link de uso único enviado por e-mail, que não pede a senha atual. Proposta: aceitar como exceção no MVP ou autorizar uma tela de troca de senha |
| 15.1.1 | Prazos documentados para corrigir dependências vulneráveis | Não há prazos. Hoje, vulnerabilidade crítica reprova o CI. Proposta: crítica, antes da próxima entrega; alta, 30 dias; demais, 90 dias |
| 15.2.1 | Componentes dentro desses prazos | Depende do item anterior |

### Dependem da implantação

| Item | Exigência | Observação |
|---|---|---|
| 12.1.1 | TLS 1.2 ou 1.3 | O ambiente local é HTTP. Ver [operação](../operations/BACKUP.md#publicar-atrás-de-https) |
| 12.2.1 | TLS em toda conexão externa | O mesmo |
| 12.2.2 | Certificado público confiável | O mesmo |

### Atendidos

| Item | Exigência | Evidência |
|---|---|---|
| 1.2.1, 1.2.3, 3.2.2 | Codificação de saída | React escapa o texto e a API só gera JSON; nenhum uso de `dangerouslySetInnerHTML` |
| 1.2.2 | URLs dinâmicas seguras | Links internos com IDs e filtros codificados; nenhum link é montado com texto do usuário |
| 1.2.4 | Consultas parametrizadas | JPA e `JdbcClient` com parâmetros; regras de injeção de SQL do ZAP sem alerta |
| 1.3.2 | Sem `eval` | CSP sem `unsafe-eval`. O zod tentava usá-lo; corrigido no I7 e verificado no E2E |
| 2.1.1 | Regras de validação documentadas | [Contrato OpenAPI](../api/openapi.json) e D13 no [plano](../PLANO.md#9-decisões-da-dupla) |
| 2.2.1, 2.2.2 | Validação positiva no servidor | Bean Validation, enums e CHECK no banco |
| 2.3.1 | Etapas na ordem | `Questionario`, triggers de conclusão e pré-requisitos da aprovação |
| 3.2.1 | Conteúdo não interpretado fora do contexto | `nosniff`, CSP `default-src 'none'` na API e `Cross-Origin-Resource-Policy` |
| 3.3.1 | Cookies `Secure` com prefixo | `__Host-` no CSRF e `__Secure-` na sessão. Corrigido no I7 |
| 3.4.1 | HSTS de um ano | `nginx.conf` e API, quando o acesso original é HTTPS. Estendido aos arquivos estáticos no I7 |
| 3.4.2 | CORS restrito | Não habilitado: `outraOrigemNaoRecebePermissaoCors` |
| 3.5.1, 3.5.3 | CSRF e métodos adequados | `escritaSemCsrfERejeitada`; GET não altera dados |
| 4.1.1 | `Content-Type` com charset | Conferido nas respostas. Corrigido no I7 para HTML, CSS, scripts e SVG |
| 6.1.1, 6.3.1 | Defesa contra força bruta, documentada e aplicada | [Segurança](../architecture/SEGURANCA.md) e T14 |
| 6.2.1, 6.2.4, 6.2.5, 6.2.8 | Tamanho, senhas comuns, composição livre, sem alteração | 12 a 128 caracteres; lista das 5.000 mais comuns com esse tamanho; `PoliticaSenhaTest` |
| 6.2.2 | A pessoa consegue trocar a senha | Pelo link enviado por e-mail: `SenhaTest` |
| 6.2.6, 6.2.7 | Campo mascarado; colar e gerenciadores permitidos | `type="password"` e `autocomplete`; nada bloqueia a colagem |
| 6.3.2 | Sem contas padrão | As contas de demonstração só existem no perfil `dev` e com senha definida no `.env` |
| 6.4.1, 6.4.2 | Convite aleatório e curto; sem pergunta secreta | 256 bits, uso único, 24 h: `SenhaTest` |
| 7.2.1, 7.2.2, 7.2.3 | Token de sessão verificado no servidor, dinâmico e imprevisível | Tokens opacos de 256 bits: `AutenticacaoTest` |
| 7.2.4 | Novo login troca o token e encerra a sessão atual | A sessão anterior continuava válida. Corrigido no I7: `RNF01_novoLoginNoMesmoNavegador...` |
| 7.4.1, 7.4.2 | Logout, expiração e desativação encerram a sessão | `logoutInvalidaOAcessoDeImediato`, `RF23_desativacao...` |
| 8.1.1 | Regras de autorização documentadas | PDF, seção 5, e [plano](../PLANO.md#5-api) |
| 8.2.1, 8.2.2, 8.3.1 | Autorização por função e por dado, no servidor | `AutorizacaoRotasTest`, T10, RLS |
| 11.4.1 | Só funções de hash aprovadas | SHA-256 para tokens e Argon2id para senhas |
| 13.4.1 | Sem metadados de controle de versão | As imagens só recebem o programa e os arquivos da interface |
| 14.2.1 | Nada sensível na URL | O token do link vai no fragmento, que não chega ao servidor |
| 14.3.1 | Dados apagados do navegador ao fim da sessão | Ocorria só no logout. Estendido no I7 à sessão que expira: `cliente.test.ts` |
| 15.3.1 | Só os campos necessários na resposta | DTOs próprios; o hash da senha nunca sai da API |

### Não se aplicam

| Itens | Motivo |
|---|---|
| 1.2.5, 1.3.1, 1.5.1 | Não há comandos do sistema, editor de HTML nem leitura de XML |
| 3.5.2 | A proteção é por token, não por pré-verificação de CORS |
| 4.4.1 | Não há WebSocket |
| 5.2.1, 5.2.2, 5.3.1, 5.3.2 | Não há envio de arquivos. Rever com a importação de CSV, na V2 |
| 9.1.1, 9.1.2, 9.1.3, 9.2.1 | Os tokens são opacos, não autocontidos |
| 10.4.1 a 10.4.5 | Não há servidor OAuth |
| 11.3.1, 11.3.2 | A aplicação não cifra dados |

## Nível 2: itens mais relevantes

Seleção, não o nível completo.

| Situação | Itens |
|---|---|
| Atende | 2.3.3 e 2.3.4 (transações e bloqueios); 3.3.2, 3.3.4, 3.4.3 a 3.4.6 (cookies, CSP, `Referrer-Policy`); 6.2.9 a 6.2.11 (senhas longas, sem troca periódica, sem nome do produto); 6.4.3 (recuperação); 7.3.2 (limite absoluto de 7 dias); 7.4.3 e 7.4.4 (troca de senha encerra sessões, logout visível); 8.4.1 (isolamento entre organizações); 11.4.2 e 11.5.1 (Argon2id, aleatoriedade); 13.2.3, 13.4.2 a 13.4.5 (sem credencial padrão, `TRACE` ou documentação exposta); 14.3.2 e 14.3.3 (`no-store`, nada no armazenamento do navegador); 15.3.3 (campos permitidos por rota); 16.2.2, 16.3.1, 16.5.1 (UTC, autenticação auditada, erro genérico) |
| Parcial | 2.4.1: limites só em login e senha. 3.3.3: os cookies de sessão usam `__Secure-`, para manter o caminho restrito. 7.4.5: o administrador encerra sessões ao desativar a conta. 13.2.2: a API também guarda a credencial do dono do banco, para as migrations |
| Não atende | 6.2.12 (senhas vazadas); 6.3.3 (segundo fator); 7.3.1 (limite de inatividade); 7.5.1 (nova autenticação antes de trocar e-mail); 7.5.2 (lista de sessões); 13.3.1 (cofre de segredos); 15.1.2 (SBOM); 16.3.2 (403 fora da auditoria); 16.4.3 (log em outro sistema) |

Os itens não atendidos do nível 2 não são exigidos pelo PDF para o MVP. Devem ser reavaliados antes de usar dados reais.
