---
name: cloudpath-architecture
description: Projeta módulos, contratos e dependências do CloudPath e escreve ADRs. Use ao criar módulo, mudar fronteira, adicionar biblioteca ou tomar decisão difícil de reverter.
---
# Arquitetura

1. Leia os ADRs em `docs/decisions/` e `docs/architecture/ARQUITETURA.md`.
2. Prefira o que já existe. Biblioteca nova precisa de motivo, versão estável e compatibilidade conferida na fonte oficial.
3. Respeite as fronteiras: `shared` não conhece módulos; módulos conversam pela camada `application`.
4. Decisão relevante vira ADR numerado: contexto, alternativas, decisão, consequências, estado e evidência.
5. Mudança material espera aprovação dos autores.

Não adotar microsserviços, Kubernetes, event sourcing ou filas sem requisito e ADR.

**Checklist:** `ArquiteturaTest` cobre a nova regra; diagrama atualizado; impacto em dados e segurança descrito.

**Resultado:** ADR e, se houver, contrato e diagrama atualizados.
