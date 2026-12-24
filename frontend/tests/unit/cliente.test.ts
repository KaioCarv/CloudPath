import { expect, test } from 'vitest';
import { criarCliente } from '../../src/app/cliente';
import { consultaSessao } from '../../src/features/identity/api';
import { requisitar } from '../../src/lib/api';
import { problema, simularApi } from './suporte';

const semAcesso = {
  'GET /api/x': () => problema(401, 'NAO_AUTENTICADO'),
  'GET /api/auth/me': () => problema(401, 'NAO_AUTENTICADO'),
  'POST /api/auth/refresh': () => problema(401, 'NAO_AUTENTICADO'),
};

test('RNF01: sessão encerrada durante o uso apaga da memória os dados da organização', async () => {
  simularApi(semAcesso);
  const cliente = criarCliente();
  cliente.setQueryData(['sistemas'], ['sistema de outra pessoa']);
  await expect(
    cliente.fetchQuery({ queryKey: ['x'], queryFn: () => requisitar('GET', '/api/x') }),
  ).rejects.toMatchObject({ codigo: 'NAO_AUTENTICADO' });
  expect(cliente.getQueryData(['sistemas'])).toBeUndefined();
  expect(cliente.getQueryData(consultaSessao.queryKey)).toBeNull();
});

test('RNF01: o mesmo vale quando é a própria consulta da sessão que descobre o encerramento', async () => {
  simularApi(semAcesso);
  const cliente = criarCliente();
  cliente.setQueryData(['sistemas'], ['sistema de outra pessoa']);
  expect(await cliente.fetchQuery(consultaSessao)).toBeNull();
  expect(cliente.getQueryData(['sistemas'])).toBeUndefined();
});
