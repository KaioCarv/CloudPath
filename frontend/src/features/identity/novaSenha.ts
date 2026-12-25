import { z } from 'zod';

/** Os mesmos limites da API. A lista de senhas comuns só é conferida lá. */
export const camposNovaSenha = {
  senha: z
    .string()
    .min(12, 'Use ao menos 12 caracteres.')
    .max(128, 'Use no máximo 128 caracteres.'),
  confirmacao: z.string(),
};

export const senhasIguais = (d: { senha: string; confirmacao: string }) =>
  d.senha === d.confirmacao;

export const senhasDiferentes = {
  path: ['confirmacao'],
  message: 'As senhas não são iguais.',
};

export const DICA_NOVA_SENHA = 'Ao menos 12 caracteres. Uma frase fácil de lembrar funciona bem.';
