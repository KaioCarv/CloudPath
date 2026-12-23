import { expect, test } from 'vitest';
import { z } from 'zod';
import { requisitar } from '../../src/lib/api';
import { json, problema, simularApi, vazio } from './suporte';

test('escrita obtém e envia o token CSRF', async () => {
  const chamadas = simularApi({ 'POST /api/x': vazio });
  await requisitar('POST', '/api/x', { corpo: { a: 1 } });
  expect(chamadas.map((c) => c.rota)).toEqual(['GET /api/auth/csrf', 'POST /api/x']);
  expect(chamadas[1]?.cabecalhos.get('X-XSRF-TOKEN')).toBe('token-csrf');
});

test('chamadas simultâneas com acesso expirado renovam a sessão uma única vez', async () => {
  let renovada = false;
  const recurso = () => (renovada ? json({ ok: true }) : problema(401, 'NAO_AUTENTICADO'));
  const chamadas = simularApi({
    'GET /api/a': recurso,
    'GET /api/b': recurso,
    'POST /api/auth/refresh': async () => {
      await new Promise((r) => setTimeout(r, 10));
      renovada = true;
      return vazio();
    },
  });
  const esquema = z.object({ ok: z.boolean() });
  const respostas = await Promise.all([
    requisitar('GET', '/api/a', { esquema }),
    requisitar('GET', '/api/b', { esquema }),
  ]);
  expect(respostas).toEqual([{ ok: true }, { ok: true }]);
  expect(chamadas.filter((c) => c.rota === 'POST /api/auth/refresh')).toHaveLength(1);
});

test('sem renovação possível, devolve o erro original e não repete', async () => {
  const chamadas = simularApi({
    'GET /api/a': () => problema(401, 'NAO_AUTENTICADO'),
    'POST /api/auth/refresh': () => problema(401, 'NAO_AUTENTICADO'),
  });
  await expect(requisitar('GET', '/api/a')).rejects.toMatchObject({ codigo: 'NAO_AUTENTICADO' });
  expect(chamadas.filter((c) => c.rota === 'GET /api/a')).toHaveLength(1);
});

test('credenciais inválidas não disparam renovação', async () => {
  const chamadas = simularApi({
    'POST /api/auth/login': () => problema(401, 'CREDENCIAIS_INVALIDAS'),
  });
  await expect(requisitar('POST', '/api/auth/login', { corpo: {} })).rejects.toMatchObject({
    codigo: 'CREDENCIAIS_INVALIDAS',
  });
  expect(chamadas.some((c) => c.rota.includes('refresh'))).toBe(false);
});

test('resposta fora do contrato, erro sem corpo e falha de rede viram erros claros', async () => {
  simularApi({
    'GET /api/a': () => json({ inesperado: 1 }),
    'GET /api/b': () => new Response('<html>', { status: 502 }),
    'GET /api/c': () => Promise.reject(new TypeError('rede')),
  });
  const esquema = z.object({ ok: z.boolean() });
  await expect(requisitar('GET', '/api/a', { esquema })).rejects.toMatchObject({
    codigo: 'RESPOSTA_INVALIDA',
  });
  await expect(requisitar('GET', '/api/b')).rejects.toMatchObject({ codigo: 'ERRO_INESPERADO' });
  await expect(requisitar('GET', '/api/c')).rejects.toMatchObject({ codigo: 'SEM_CONEXAO' });
});
