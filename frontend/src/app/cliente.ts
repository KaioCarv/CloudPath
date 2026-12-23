import { QueryCache, QueryClient } from '@tanstack/react-query';
import { consultaSessao } from '../features/identity/api';
import { ApiError, semSessao } from '../lib/api';

export function criarCliente() {
  const cliente: QueryClient = new QueryClient({
    queryCache: new QueryCache({
      // Sessão encerrada durante o uso: volta ao login.
      onError: (erro) => {
        if (semSessao(erro)) cliente.setQueryData(consultaSessao.queryKey, null);
      },
    }),
    defaultOptions: {
      queries: {
        staleTime: 10_000,
        // Repetir só ajuda em falha de rede ou do servidor.
        retry: (tentativas, erro) =>
          tentativas < 1 && erro instanceof ApiError && (erro.status === 0 || erro.status >= 500),
      },
    },
  });
  return cliente;
}
