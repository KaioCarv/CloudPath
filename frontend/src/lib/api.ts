import { z } from 'zod';

const esquemaProblema = z.object({
  codigo: z.string(),
  title: z.string(),
  correlacaoId: z.string().nullish(),
  camposInvalidos: z.array(z.object({ campo: z.string(), mensagem: z.string() })).default([]),
});

export type CampoInvalido = { campo: string; mensagem: string };

export class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly codigo: string,
    mensagem: string,
    readonly correlacaoId: string | null = null,
    readonly camposInvalidos: CampoInvalido[] = [],
    readonly esperaSegundos: number | null = null,
    /** Corpo original, para detalhes próprios de um código de erro. */
    readonly corpo: unknown = null,
  ) {
    super(mensagem);
    this.name = 'ApiError';
  }
}

export const semSessao = (erro: unknown) =>
  erro instanceof ApiError && erro.codigo === 'NAO_AUTENTICADO';

type Metodo = 'GET' | 'POST' | 'PATCH' | 'PUT' | 'DELETE';

const lerTokenCsrf = () => /(?:^|;\s*)__Host-XSRF-TOKEN=([^;]+)/.exec(document.cookie)?.[1];

async function chamar(metodo: Metodo, caminho: string, corpo?: unknown): Promise<Response> {
  const resposta = await enviar(metodo, caminho, corpo);
  if (metodo === 'GET' || resposta.status !== 403) return resposta;
  // Outra resposta pode trocar o cookie entre a leitura do token e o envio. A recusa ocorre antes de
  // qualquer processamento, e por isso repetir uma vez é seguro.
  const { codigo } = await converterErro(resposta.clone());
  return codigo === 'CSRF_INVALIDO' ? enviar(metodo, caminho, corpo) : resposta;
}

async function enviar(metodo: Metodo, caminho: string, corpo?: unknown): Promise<Response> {
  const cabecalhos: Record<string, string> = { Accept: 'application/json' };
  if (corpo !== undefined) cabecalhos['Content-Type'] = 'application/json';
  try {
    if (metodo !== 'GET') {
      if (!lerTokenCsrf()) await fetch('/api/auth/csrf');
      cabecalhos['X-XSRF-TOKEN'] = lerTokenCsrf() ?? '';
    }
    return await fetch(caminho, {
      method: metodo,
      headers: cabecalhos,
      ...(corpo === undefined ? {} : { body: JSON.stringify(corpo) }),
    });
  } catch {
    throw new ApiError(0, 'SEM_CONEXAO', 'Não foi possível falar com o servidor.');
  }
}

async function converterErro(resposta: Response): Promise<ApiError> {
  const corpo: unknown = await resposta.json().catch(() => null);
  const problema = esquemaProblema.safeParse(corpo);
  if (!problema.success) {
    return new ApiError(resposta.status, 'ERRO_INESPERADO', 'O servidor respondeu com erro.');
  }
  const { codigo, title, correlacaoId, camposInvalidos } = problema.data;
  const espera = Number(resposta.headers.get('Retry-After'));
  return new ApiError(
    resposta.status,
    codigo,
    title,
    correlacaoId ?? null,
    camposInvalidos,
    espera > 0 ? espera : null,
    corpo,
  );
}

let renovacaoEmCurso: Promise<boolean> | null = null;

/**
 * Uma renovação por vez, inclusive entre abas: o servidor trata o uso repetido do mesmo token como
 * roubo e encerra a sessão.
 */
function renovarSessao(): Promise<boolean> {
  const renovar = async () => (await chamar('POST', '/api/auth/refresh')).ok;
  renovacaoEmCurso ??= (
    'locks' in navigator
      ? navigator.locks.request('cloudpath-renovacao', renovar)
      : (renovar() as Promise<boolean>)
  ).finally(() => {
    renovacaoEmCurso = null;
  });
  return renovacaoEmCurso;
}

/** Faz a chamada e valida a resposta. Se o acesso expirou, renova a sessão e repete uma vez. */
export async function requisitar<T>(
  metodo: Metodo,
  caminho: string,
  opcoes: { corpo?: unknown; esquema?: z.ZodType<T> } = {},
): Promise<T> {
  let resposta = await chamar(metodo, caminho, opcoes.corpo);
  if (resposta.status === 401) {
    const erro = await converterErro(resposta);
    if (!semSessao(erro) || !(await renovarSessao())) throw erro;
    resposta = await chamar(metodo, caminho, opcoes.corpo);
  }
  if (!resposta.ok) throw await converterErro(resposta);
  if (!opcoes.esquema) return undefined as T;

  const dados = opcoes.esquema.safeParse(await resposta.json().catch(() => null));
  if (!dados.success) {
    throw new ApiError(resposta.status, 'RESPOSTA_INVALIDA', 'Resposta inesperada do servidor.');
  }
  return dados.data;
}
