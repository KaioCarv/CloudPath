import type { FieldPath, FieldValues, UseFormSetError } from 'react-hook-form';
import { ApiError } from './api';

export const temCodigo = (erro: unknown, codigo: string) =>
  erro instanceof ApiError && erro.codigo === codigo;

export function mensagemDeErro(erro: unknown) {
  if (!(erro instanceof ApiError)) return 'Ocorreu um erro inesperado. Tente novamente.';
  if (erro.esperaSegundos) {
    const minutos = Math.ceil(erro.esperaSegundos / 60);
    return `Muitas tentativas. Tente novamente em ${minutos} ${minutos === 1 ? 'minuto' : 'minutos'}.`;
  }
  return erro.message;
}

/**
 * Leva a recusa do servidor ao campo correspondente. Posições de lista chegam como `itens[0].nome`, que o
 * formulário chama de `itens.0.nome`.
 */
export function mostrarErrosNosCampos<T extends FieldValues>(
  erro: unknown,
  campos: FieldPath<T>[],
  definir: UseFormSetError<T>,
) {
  if (!(erro instanceof ApiError)) return;
  erro.camposInvalidos.forEach(({ campo, mensagem }, i) => {
    const nome = campo.replace(/\[(\d+)\]/g, '.$1');
    const alvo = campos.find((c) => c === nome);
    const texto = mensagem.charAt(0).toUpperCase() + mensagem.slice(1);
    if (alvo) definir(alvo, { message: `${texto}.` }, { shouldFocus: i === 0 });
  });
}
