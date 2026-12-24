import { useState, type Ref } from 'react';
import { Alert } from '../../components/ui/Alert';
import { FormField } from '../../components/ui/FormField';
import { Select } from '../../components/ui/Select';
import { mensagemDeErro } from '../../lib/erros';
import { useAtraso } from '../../lib/useAtraso';
import { useSistemas, type Referencia } from './api';

type Props = {
  valor: Referencia | null;
  aoMudar: (sistema: Referencia | null) => void;
  /** Sistema que não pode ser escolhido. */
  excetoId: string;
  erro?: string | undefined;
  ref?: Ref<HTMLSelectElement>;
};

const LIMITE = 50;

/** Escolha de um sistema do inventário, com busca por nome no servidor. */
export function SeletorSistema({ valor, aoMudar, excetoId, erro, ref }: Props) {
  const [busca, definirBusca] = useState('');
  const consulta = useSistemas({ nome: useAtraso(busca.trim()) }, 0, LIMITE);
  const encontrados = (consulta.data?.itens ?? []).filter((s) => s.id !== excetoId);
  // O escolhido continua disponível mesmo que a busca atual não o encontre.
  const sistemas =
    valor && !encontrados.some((s) => s.id === valor.id) ? [valor, ...encontrados] : encontrados;

  const dica = () => {
    if (consulta.isPending) return 'Carregando sistemas…';
    if (consulta.isSuccess && encontrados.length === 0) return 'Nenhum sistema encontrado.';
    if ((consulta.data?.totalItens ?? 0) > LIMITE) {
      return `Mostrando os ${LIMITE} primeiros. Use a busca para encontrar os demais.`;
    }
    return 'Sistemas do inventário da sua organização.';
  };

  return (
    <>
      <FormField
        rotulo="Buscar sistema"
        type="search"
        autoComplete="off"
        maxLength={160}
        value={busca}
        onChange={(e) => definirBusca(e.target.value)}
        onKeyDown={(e) => {
          // Enter na busca não pode enviar o formulário incompleto.
          if (e.key === 'Enter') e.preventDefault();
        }}
      />
      {consulta.isError && <Alert tom="erro">{mensagemDeErro(consulta.error)}</Alert>}
      <Select
        ref={ref}
        rotulo="Sistema de destino"
        dica={dica()}
        vazio="Selecione"
        opcoes={sistemas.map((s) => ({ valor: s.id, rotulo: s.nome }))}
        erro={erro}
        value={valor?.id ?? ''}
        onChange={(e) => aoMudar(sistemas.find((s) => s.id === e.target.value) ?? null)}
      />
    </>
  );
}
