# ADR 0012: Prazos para corrigir vulnerabilidades

- **Estado:** Aceito em 2026-12-24 (D17)
- **Relacionados:** RNF14; ASVS 15.1.1 e 15.2.1; ADR 0008

**Contexto.** O PDF pede falha do pipeline em achado crítico. O ASVS pede prazos documentados para os demais.

**Decisão dos autores**

| Gravidade | Prazo |
|---|---|
| Crítica | **Bloqueia a entrega** até ser corrigida |
| Alta | 30 dias |
| Média e baixa | 90 dias |

**Detalhes adotados na implementação**

- O prazo conta da data em que o projeto detecta a falha. Vale a gravidade informada pelo Trivy.
- **Alcance:** as imagens de todos os serviços do Compose, as dependências npm, inclusive de desenvolvimento, e as bibliotecas Java. O CI obtém a lista de imagens do próprio `compose.yaml`: serviço novo entra sozinho.
- **Crítica sem correção disponível também bloqueia.** Resta trocar ou remover o componente.
- "Entrega" é um commit com o CI aprovado. O CI roda a cada push e toda segunda-feira, porque uma falha pode ser divulgada sem que o código mude.
- As que não são críticas ficam registradas, com data-limite, em [segurança](../architecture/SEGURANCA.md#vulnerabilidades-em-aberto).
- Exceção exige decisão dos autores, com motivo e prazo.

**Efeito imediato.** Ao ampliar o alcance, o Trivy encontrou a CVE-2025-68121, crítica, na imagem oficial do PostgreSQL. Ela está no `gosu`, que troca de usuário quando o contêiner inicia como root. A imagem do projeto agora é derivada da oficial, sem o `gosu`, com os pacotes atualizados e sem root.

**Alternativa.** Ignorar o achado, pois o `gosu` não usa TLS: seria uma exceção permanente, reavaliada a cada nova falha do mesmo programa.

**Consequências.** Uma falha divulgada em componente de terceiros pode bloquear a entrega sem mudança no projeto. O CI informa a falha depois do push; impedir a junção de código reprovado depende de proteger a branch `main` nas configurações do GitHub.
