# Segurança

Estado: incremento 7, com as decisões D14 a D18. Ver também o [checklist ASVS](../testing/ASVS.md) e a [varredura com o ZAP](../testing/SEGURANCA_DINAMICA.md).

| Ameaça | Controle | Evidência |
|---|---|---|
| Acesso a dados de outra organização | RLS, FK composta, 404 idêntico ao de inexistente | `EsquemaTest`, `AutorizacaoRotasTest`, E2E T10 |
| Vínculo com sistema de outra organização | 404 igual ao de inexistente na API; FK composta no banco | T15 em `InventarioTest` e `EsquemaTest` |
| Item alcançado por outro sistema | Busca sempre pelo par sistema e item | `T10_itemAninhado...` |
| Visão que ignora o isolamento | `security_invoker`, exigido de toda visão por teste | `visoesRespeitam...` |
| Rota nova sem permissão | Teste que compara todas as rotas à matriz declarada | `AutorizacaoRotasTest` |
| Modelo de decisão adulterado depois de publicado | Triggers, que valem também para o dono das tabelas, e privilégio mínimo | `RF14_modeloPublicadoEImutavel...`, `RF14_publicacaoEEdicao...` |
| Administrador mudar a árvore de outra organização ou a global | RLS; modelo global sem política de escrita | `D1_modeloGlobal...`, `AutorizacaoRotasTest` |
| Árvore com ciclo ou incompleta em uso | Validação antes de publicar e ao montar o motor | T12 em `ModeloTest` e `ValidadorGrafoTest` |
| Avaliação ou recomendação adulterada depois de concluída | Triggers, que valem também para o dono, e privilégio mínimo | T16 em `EsquemaTest` |
| Alteração da avaliação de outra pessoa | Só o autor responde e conclui (D4) | `D4_soOAutor...` |
| Resultado forjado pelo cliente | A API recebe só respostas; caminho e estratégia vêm do motor | `AvaliacaoTest` |
| Autor aprovar a própria avaliação | 403 na API e trigger no banco, mesmo acumulando perfis | T19 em `RevisaoTest` e `EsquemaTest` |
| Decisão do gestor alterada ou apagada depois | Tabelas só de inserção, também para o dono; a recomendação fica à parte | `RN05_revisaoEPreRequisito...` |
| Aprovação sem analisar restrição ou, em Retire, sem plano | 409 com as pendências, conforme a estratégia que se quer aprovar | RN06 e RN07 em `RevisaoTest` |
| Adivinhação de senha | Limites por conta e origem (5), conta (20) e origem (50) em 15 min | T14, `LimitadorLoginTest` |
| Descoberta de contas no login | Mesma resposta e mesmo cálculo de hash | `recusasSaoIndistinguiveis` (conteúdo; o tempo não foi medido) |
| Descoberta de contas na recuperação | 202 antes de consultar a conta; mesmo limite para todos | `RF23_respostaIdentica...`, `RNF01_limiteDePedidos...` (conteúdo; o tempo não foi medido) |
| Uso indevido do link de senha | 256 bits, só hash no banco, uso único atômico, 30 min ou 24 h, um vigente por pessoa | `SenhaTest`, `EsquemaTest` |
| Link de senha usado, substituído ou vencido voltar a valer | Verificação a cada uso; trigger e CHECK no banco; exclusão 30 dias após vencer | `RF23_linkEncerradoNaoVolta...`, `D15_linkDeSenha...` |
| Troca de senha em um navegador esquecido aberto | Exige a senha atual, com o mesmo limite de falhas do login; aviso por e-mail | `AlterarSenhaTest` |
| Link apontando para site falso | Endereço fixo na configuração, sem usar `Host` | `linkUsaOEnderecoConfigurado...` |
| Senha previsível | 12 a 128 caracteres, lista das 5.000 mais comuns, sem nome do e-mail ou do produto | `PoliticaSenhaTest` |
| Sessão que sobrevive à troca de senha ou à desativação | Revogação na mesma transação, com bloqueio da linha do usuário | `loginComSenhaTrocada...`, `RF23_desativacao...`, `RF23_trocaASenhaMantem...` |
| Organização sem administrador | Contagem serializada por organização | `administradoresNaoSeDesativam...` |
| Tomada de conta por administrador | Não vê nem define senha; não gera link para quem já tem senha; troca de e-mail é auditada e avisada ao endereço anterior | `GestaoUsuariosTest` |
| Roubo de token | `HttpOnly`, `Secure`, `Strict`, prefixo `__Secure-`; só hash no banco; detecção de reuso após 10 s | `AutenticacaoTest` |
| CSRF | Token em toda escrita, inclusive login; cookie `__Host-` | `escritaSemCsrfERejeitada` |
| Sessão esquecida ao entrar de novo ou expirar | O novo login encerra a anterior; a interface apaga da memória os dados da organização | `RNF01_novoLoginNoMesmoNavegador...`, `cliente.test.ts` |
| XSS | CSP sem `unsafe-inline`, React, cookies ilegíveis ao script | E2E |
| Alteração da auditoria | Triggers e privilégio. Só a limpeza apaga, e nunca registro com menos de 30 dias | `auditoriaAceitaSomenteInsercao`, `D10_auditoriaSoSaiPelaLimpeza...` |
| Limpeza apagar demais, por configuração errada ou em outra organização | Prazos mínimos na API e no banco; RLS | `D10_bancoRecusaPrazo...`, `T10_limpezaNaoAlcanca...` |
| Vazamento em erro ou log | RFC 9457 sem detalhes; auditoria só com identificadores | `SegurancaWebTest`, `TratadorErrosTest` |
| Dependência vulnerável | Crítica bloqueia a entrega; demais têm prazo ([ADR 0012](../decisions/0012-correcao-de-vulnerabilidades.md)). Trivy em todas as imagens, CodeQL e Dependabot | CI, `RESULTADOS.md` |
| Leitura de um backup copiado | Cifra com AES-256; arquivo acessível só a quem o criou; descarte após 90 dias ([ADR 0011](../decisions/0011-backup-cifrado.md)) | `scripts/testar-backup.sh` |
| Backup que não restaura | Leitura completa ao criar; ensaio que compara o banco restaurado com a origem | `scripts/ensaiar-restauracao.sh` |

## Vulnerabilidades em aberto

Prazos do [ADR 0012](../decisions/0012-correcao-de-vulnerabilidades.md). Nenhuma crítica. As imagens do banco, da API e da interface não têm nenhuma conhecida em 2026-12-24.

| Componente | Vulnerabilidade | Detectada em | Corrigir até |
|---|---|---|---|
| Mailpit 1.35.1, só no ambiente local | CVE-2026-124747, alta, no `wget` do BusyBox | 2026-12-23 | 2027-01-22 |
| Mailpit 1.35.1, só no ambiente local | CVE-2026-38753 e CVE-2026-38755, médias, e CVE-2025-60876, baixa, no BusyBox | 2026-12-24 | 2027-03-24 |

O Mailpit roda sem root, em memória, e não executa o `wget`. A versão 1.35.1 era a mais recente em 2026-12-24. Se não houver outra até o prazo, a correção é atualizar os pacotes em uma imagem derivada, como foi feito com o PostgreSQL.

## Riscos conhecidos

- **Bloqueio de conta alheia:** 20 falhas bloqueiam a conta por até 15 minutos, inclusive para a pessoa legítima. É o custo de conter ataques distribuídos.
- **Troca de e-mail pelo administrador:** quem troca o e-mail de alguém por um que controla pode pedir a redefinição. O controle é detectivo: auditoria e aviso ao endereço anterior.
- **E-mail único global:** ao cadastrar, o administrador recebe 409 se o e-mail existir em outra organização. Decorre de L8, do plano.
- **Logins simultâneos:** a tentativa é reservada antes de conferir a senha. Mais de 5 logins corretos ao mesmo tempo, com a mesma conta e origem, recebem 429.
- **Texto livre no inventário, nas avaliações e nas revisões:** descrição, justificativa, evidência, restrição, parecer e motivo podem receber dado sensível por engano, e em avaliação concluída, pré-requisito e revisão o texto não pode mais ser apagado. As telas orientam a não incluir senhas, código-fonte ou dados pessoais; não há detecção automática.
- **Validade científica de versões da organização:** o sistema valida a estrutura da árvore, não o conteúdo. Uma versão própria não tem o respaldo do artigo; por isso a tela mostra a origem, a base e a descrição.
- **Relatório fora do sistema:** o PDF e o JSON trazem os nomes de quem avaliou e revisou e os textos digitados, sem e-mail. Depois de baixados, o acesso deixa de ser controlado pelo CloudPath.
- **Senha dos backups:** fica no `.env`, na mesma máquina do banco. A cifra protege as cópias levadas para outro lugar, não um invasor que já controle essa máquina. Perder a senha é perder os backups.
- **Descarte dos backups:** só ocorre quando o script roda, e só na pasta dele. Ver [backup](../operations/BACKUP.md).
- **Auditoria sem tela:** a trilha é gravada e guardada por 365 dias, mas a consulta exige acesso ao banco (D18).
- **Limite em memória:** reiniciar a API zera as contagens.
- **Bloqueio de e-mail inexistente** vai para o log, sem auditoria, pois não há organização a que associar.
- **Credencial do dono do banco** fica no ambiente da API, para o Flyway. Em produção, as migrations devem rodar à parte.
- **ESLint 9** não recebe mais correções. Depende do suporte de `eslint-plugin-jsx-a11y` ao ESLint 10. É ferramenta de desenvolvimento e não vai para a aplicação.
