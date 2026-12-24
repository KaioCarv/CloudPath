import { MutationCache, QueryCache, QueryClient } from '@tanstack/react-query';
import { consultaSessao } from '../features/identity/api';
import { ApiError, semSessao } from '../lib/api';

export function criarCliente() {
  // Quem usar o navegador depois não pode encontrar em memória os dados da sessão anterior.
  const esquecerDados = () =>
    cliente.removeQueries({ predicate: (q) => q.queryKey[0] !== consultaSessao.queryKey[0] });
  // Sessão encerrada durante o uso: volta ao login.
  const onError = (erro: Error) => {
    if (!semSessao(erro)) return;
    esquecerDados();
    cliente.setQueryData(consultaSessao.queryKey, null);
  };
  const cliente: QueryClient = new QueryClient({
    queryCache: new QueryCache({
      onError,
      onSuccess: (dados, consulta) => {
        if (dados === null && consulta.queryKey[0] === consultaSessao.queryKey[0]) esquecerDados();
      },
    }),
    mutationCache: new MutationCache({ onError }),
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
