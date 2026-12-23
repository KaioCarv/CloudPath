---
name: cloudpath-design-system
description: Cria e altera telas e componentes do CloudPath com tokens, estados e acessibilidade consistentes. Use em qualquer mudança visual no frontend.
---
# Design system

1. Leia `docs/design-system/DESIGN_SYSTEM.md`.
2. Defina objetivo da tela, perfil, dados reais da API e estados carregando, vazio, erro e sem permissão.
3. Reutilize `components/ui`. Componente novo entra no catálogo do documento.
4. Use apenas tokens de `src/styles/tokens.css`.
5. Mantenha distintos recomendação do modelo, revisão do gestor e conteúdo de IA.
6. Teste componente com Testing Library e a tela com Playwright e axe, em 1280 px e 375 px.
7. Olhe a captura de tela e percorra o fluxo só com teclado.

**Checklist:** rótulos; foco visível e devolvido após diálogos; contraste 4,5:1 em texto e 3:1 em controles; erro associado ao campo; sem indicador inventado.

**Resultado:** tela funcional, testes e catálogo atualizado. axe sem violações não equivale a conformidade WCAG.
