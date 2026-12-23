---
name: cloudpath-devops
description: Mantém Docker Compose, build, CI, scanners e procedimentos operacionais do CloudPath. Use ao alterar infraestrutura, variáveis de ambiente, imagens ou workflows.
---
# DevOps

1. Fixe versões de imagens e ações. Evite `latest`.
2. Variável nova entra em `.env.example`, sem valor secreto, e no README.
3. Serviço novo tem healthcheck e usuário sem privilégio quando possível.
4. Portas locais ficam em `127.0.0.1`.
5. Valide: `docker compose config -q`, subida com `--wait`, actionlint, Trivy e gitleaks.
6. Achado crítico falha o CI. Exceção registra ID, motivo e prazo.

Push, deploy e exclusão de volumes exigem autorização.

**Resultado:** ambiente reproduzível, comandos verificados e README atualizado.
