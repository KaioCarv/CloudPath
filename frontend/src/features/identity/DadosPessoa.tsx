import type { ReactNode } from 'react';
import { Badge } from '../../components/ui/Badge';
import { NOME_PERFIL, type Perfil, type Usuario } from './api';

export function ListaPerfis({ perfis }: { perfis: Perfil[] }) {
  if (perfis.length === 0) return <span className="text-texto-secundario">Nenhum perfil</span>;
  return (
    <ul className="flex flex-wrap gap-1.5">
      {perfis.map((p) => (
        <li key={p} className="flex">
          <Badge>{NOME_PERFIL[p]}</Badge>
        </li>
      ))}
    </ul>
  );
}

export function SituacaoUsuario({
  usuario,
}: {
  usuario: Pick<Usuario, 'ativo' | 'senhaDefinida'>;
}) {
  if (!usuario.ativo) return <Badge tom="alerta">Desativado</Badge>;
  if (!usuario.senhaDefinida) return <Badge>Convite pendente</Badge>;
  return <Badge tom="sucesso">Ativo</Badge>;
}

export function DadosPessoa({ dados }: { dados: [rotulo: string, valor: ReactNode][] }) {
  return (
    <dl className="border-divisoria rounded-painel bg-superficie divide-divisoria divide-y border">
      {dados.map(([rotulo, valor]) => (
        <div key={rotulo} className="grid gap-1 px-4 py-3 sm:grid-cols-[12rem_1fr] sm:gap-4">
          <dt className="text-texto-secundario">{rotulo}</dt>
          <dd className="min-w-0 break-words">{valor}</dd>
        </div>
      ))}
    </dl>
  );
}
