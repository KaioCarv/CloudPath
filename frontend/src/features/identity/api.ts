import {
  keepPreviousData,
  queryOptions,
  useMutation,
  useQuery,
  useQueryClient,
} from '@tanstack/react-query';
import { z } from 'zod';
import { requisitar, semSessao } from '../../lib/api';
import { esquemaPagina } from '../../lib/paginacao';

export const esquemaPerfil = z.enum(['ADMINISTRADOR', 'ANALISTA', 'GESTOR', 'PESQUISADOR']);
export type Perfil = z.infer<typeof esquemaPerfil>;

export const NOME_PERFIL: Record<Perfil, string> = {
  ADMINISTRADOR: 'Administrador',
  ANALISTA: 'Analista',
  GESTOR: 'Gestor',
  PESQUISADOR: 'Pesquisador',
};

const esquemaSessao = z.object({
  id: z.uuid(),
  nome: z.string(),
  email: z.string(),
  perfis: z.array(esquemaPerfil),
  organizacao: z.object({ id: z.uuid(), nome: z.string() }),
});
export type Sessao = z.infer<typeof esquemaSessao>;

const esquemaUsuario = z.object({
  id: z.uuid(),
  nome: z.string(),
  email: z.string(),
  perfis: z.array(esquemaPerfil),
  ativo: z.boolean(),
  senhaDefinida: z.boolean(),
  criadoEm: z.iso.datetime(),
  versao: z.number(),
});
export type Usuario = z.infer<typeof esquemaUsuario>;

const esquemaCriado = z.object({ usuario: esquemaUsuario, conviteEnviado: z.boolean() });

export type DadosUsuario = { nome: string; email: string; perfis: Perfil[] };

/** `null` significa sem sessão, o que não é um erro. */
export const consultaSessao = queryOptions({
  queryKey: ['sessao'],
  queryFn: async (): Promise<Sessao | null> => {
    try {
      return await requisitar('GET', '/api/auth/me', { esquema: esquemaSessao });
    } catch (erro) {
      if (semSessao(erro)) return null;
      throw erro;
    }
  },
  staleTime: 60_000,
});

export const useSessao = () => useQuery(consultaSessao);

/** Só decide o que exibir. Quem autoriza é o backend. */
export const useTemPerfil = (...perfis: Perfil[]) =>
  Boolean(useSessao().data?.perfis.some((p) => perfis.includes(p)));

export function useEntrar() {
  const cliente = useQueryClient();
  return useMutation({
    mutationFn: async (dados: { email: string; senha: string }) => {
      await requisitar('POST', '/api/auth/login', { corpo: dados });
      return requisitar('GET', '/api/auth/me', { esquema: esquemaSessao });
    },
    onSuccess: (sessao) => cliente.setQueryData(consultaSessao.queryKey, sessao),
  });
}

export function useSair() {
  const cliente = useQueryClient();
  return useMutation({
    mutationFn: () => requisitar('POST', '/api/auth/logout'),
    onSuccess: () => {
      // Remove dados da organização antes de outra pessoa usar o navegador.
      cliente.removeQueries({ predicate: (q) => q.queryKey[0] !== 'sessao' });
      cliente.setQueryData(consultaSessao.queryKey, null);
    },
  });
}

export const useUsuarios = (pagina: number) =>
  useQuery({
    queryKey: ['usuarios', { pagina }],
    queryFn: () =>
      requisitar('GET', `/api/usuarios?page=${pagina}&size=20`, {
        esquema: esquemaPagina(esquemaUsuario),
      }),
    placeholderData: keepPreviousData,
  });

export const useUsuario = (id: string) =>
  useQuery({
    queryKey: ['usuarios', id],
    queryFn: () =>
      requisitar('GET', `/api/usuarios/${encodeURIComponent(id)}`, { esquema: esquemaUsuario }),
  });

export function useCriarUsuario() {
  const cliente = useQueryClient();
  return useMutation({
    mutationFn: (dados: DadosUsuario) =>
      requisitar('POST', '/api/usuarios', { corpo: dados, esquema: esquemaCriado }),
    onSuccess: () => cliente.invalidateQueries({ queryKey: ['usuarios'] }),
  });
}

export function useAlterarUsuario(id: string) {
  const cliente = useQueryClient();
  return useMutation({
    mutationFn: (dados: { versao: number; ativo?: boolean } & Partial<DadosUsuario>) =>
      requisitar('PATCH', `/api/usuarios/${encodeURIComponent(id)}`, {
        corpo: dados,
        esquema: esquemaUsuario,
      }),
    onSuccess: async (usuario) => {
      cliente.setQueryData(['usuarios', id], usuario);
      // A sessão também muda quando a pessoa altera a própria conta.
      await Promise.all([
        cliente.invalidateQueries({ queryKey: ['usuarios'] }),
        cliente.invalidateQueries({ queryKey: consultaSessao.queryKey }),
      ]);
    },
  });
}

export const useReenviarConvite = (id: string) =>
  useMutation({
    mutationFn: () => requisitar('POST', `/api/usuarios/${encodeURIComponent(id)}/convite`),
  });

export const useSolicitarSenha = () =>
  useMutation({
    mutationFn: (dados: { email: string }) =>
      requisitar('POST', '/api/auth/senha/solicitar', { corpo: dados }),
  });

/** A API troca os cookies na resposta: a pessoa continua com a sessão aberta neste navegador. */
export const useAlterarSenha = () =>
  useMutation({
    mutationFn: (dados: { senhaAtual: string; senha: string }) =>
      requisitar('POST', '/api/auth/senha/alterar', { corpo: dados }),
  });

export function useDefinirSenha() {
  const cliente = useQueryClient();
  return useMutation({
    mutationFn: async (dados: { token: string; senha: string }) => {
      await requisitar('POST', '/api/auth/senha/redefinir', { corpo: dados });
      // O navegador pode ter a sessão de outra pessoa, como a de quem enviou o convite.
      await requisitar('POST', '/api/auth/logout').catch(() => undefined);
    },
    onSuccess: () => {
      cliente.removeQueries({ predicate: (q) => q.queryKey[0] !== 'sessao' });
      return cliente.resetQueries({ queryKey: consultaSessao.queryKey });
    },
  });
}
