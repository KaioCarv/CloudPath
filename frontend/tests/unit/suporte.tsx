import { QueryClientProvider } from '@tanstack/react-query';
import { render } from '@testing-library/react';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { vi } from 'vitest';
import { criarCliente } from '../../src/app/cliente';
import { rotas } from '../../src/app/rotas';

type Resultado = Response | Promise<Response>;
type Servidor = Record<string, () => Resultado>;

/** Simula apenas a rede. Rota não prevista falha de forma explícita. */
export function simularApi(servidor: Servidor) {
  const chamadas: { rota: string; cabecalhos: Headers; corpo: unknown }[] = [];
  vi.stubGlobal('fetch', async (url: string, opcoes: RequestInit = {}) => {
    const rota = `${opcoes.method ?? 'GET'} ${url}`;
    const corpo: unknown = typeof opcoes.body === 'string' ? JSON.parse(opcoes.body) : undefined;
    chamadas.push({ rota, cabecalhos: new Headers(opcoes.headers), corpo });
    if (rota === 'GET /api/auth/csrf') {
      document.cookie = '__Host-XSRF-TOKEN=token-csrf; Secure; Path=/';
      return new Response(null, { status: 204 });
    }
    const resposta = servidor[rota];
    if (!resposta) throw new Error(`Chamada não prevista: ${rota}`);
    return resposta();
  });
  return chamadas;
}

export const json = (dados: unknown, status = 200) =>
  new Response(JSON.stringify(dados), { status });

export const vazio = () => new Response(null, { status: 204 });

export const problema = (
  status: number,
  codigo: string,
  title = codigo,
  extra: HeadersInit = {},
  detalhes: object = {},
) =>
  new Response(JSON.stringify({ codigo, title, correlacaoId: 'correlacao-1', ...detalhes }), {
    status,
    headers: extra,
  });

export const sessao = (...perfis: string[]) => ({
  id: '00000000-0000-4000-8000-000000000001',
  nome: 'Pessoa Exemplo',
  email: 'pessoa@exemplo.test',
  perfis,
  organizacao: { id: '00000000-0000-4000-8000-000000000002', nome: 'Organização Exemplo' },
});

export function abrir(caminho: string) {
  const router = createMemoryRouter(rotas, { initialEntries: [caminho] });
  render(
    <QueryClientProvider client={criarCliente()}>
      <RouterProvider router={router} />
    </QueryClientProvider>,
  );
  return router;
}
