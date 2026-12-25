# ADR 0011: Backup cifrado, com guarda de até 90 dias

- **Estado:** Aceito em 2026-12-24 (D16)
- **Relacionados:** RNF03, RNF09; ADR 0010

**Contexto.** O PDF pede backup e restauração testados. O backup contém nomes, e-mails, hashes de senha e textos digitados, e conserva o que a limpeza diária já apagou do banco.

**Decisão dos autores.** Os backups são cifrados, têm acesso restrito, são guardados por até 90 dias e passam por testes de restauração.

**Detalhes adotados na implementação**

- **Cifra:** GnuPG com senha, AES-256, com derivação de chave por SHA-512 no custo máximo do formato. O conteúdo vai do banco direto para a cifra e nunca é gravado em claro no disco, nem na restauração.
- **Senha:** `CLOUDPATH_BACKUP_SENHA`, no ambiente ou no `.env`, com ao menos 20 caracteres. Não aparece em argumentos, log ou arquivo. Sem ela, não há backup em claro como alternativa: o script para.
- **Integridade:** a própria cifra acusa alteração. Cada backup é decifrado e lido por inteiro antes de ser aceito. Na restauração, isso ocorre antes de tocar no banco.
- **Acesso:** só quem executa o script lê o arquivo (`600` no Linux e no macOS; lista de acesso com um único usuário no Windows).
- **Guarda:** depois de um backup novo e conferido, o script apaga os que passaram do prazo, de 1 a 90 dias. A idade vem do nome do arquivo. Se o backup falhar, nada é apagado.
- **Teste de restauração:** `ensaiar-restauracao.sh` restaura em um banco à parte e compara estrutura, permissões e conteúdo com a origem. Roda no CI a cada push, com `testar-backup.sh`, que prova as recusas.

**Alternativas**

- Chave pública (`age` ou GnuPG assimétrico): quem faz o backup não conseguiria abri-lo, o que é melhor para produção. Exige gerar e guardar um par de chaves, sem ganho em um ambiente local. Reavaliar na implantação.
- `openssl enc`: não detecta alteração do arquivo.
- Cifrar só o disco: não protege a cópia levada para outro lugar.

**Consequências.** Perder a senha é perder os backups; ela precisa estar em um cofre, fora da máquina. Trocar a senha não altera os backups antigos. O prazo de 90 dias só se cumpre se o script rodar com regularidade, e cópias levadas para outro lugar precisam ser descartadas por quem as fez. O agendamento cabe a quem operar o ambiente.
