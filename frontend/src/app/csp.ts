import { z } from 'zod';

// Sem isto, o zod testa se pode gerar código com new Function, o que a CSP bloqueia e registra como violação.
// Precisa ser o primeiro import de main.tsx, antes da criação dos esquemas.
z.config({ jitless: true });
