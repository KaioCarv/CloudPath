const DATA = new Intl.DateTimeFormat('pt-BR', { dateStyle: 'short', timeStyle: 'short' });

/** Converte o horário UTC da API para o fuso do navegador. */
export const formatarDataHora = (iso: string) => DATA.format(new Date(iso));
