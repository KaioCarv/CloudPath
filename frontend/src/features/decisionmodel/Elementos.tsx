import { Link } from 'react-router';
import { Badge } from '../../components/ui/Badge';
import { BotaoVoltar } from '../../components/ui/BotaoVoltar';
import type { StatusModelo } from './api';

export const Status = ({ status }: { status: StatusModelo }) =>
  status === 'PUBLICADO' ? <Badge tom="sucesso">Publicado</Badge> : <Badge>Rascunho</Badge>;

export const LinkModelo = ({ modelo }: { modelo: { id: string; identificador: string } }) => (
  <Link
    to={`/modelos/${modelo.id}`}
    className="text-primaria-forte font-medium break-words underline"
  >
    {modelo.identificador}
  </Link>
);

export const VoltarAosModelos = () => <BotaoVoltar para="/modelos" destino="Modelos de decisão" />;

export const ListaDeProblemas = ({ problemas }: { problemas: string[] }) => (
  <ul aria-label="Problemas da árvore" className="mt-2 list-disc pl-5">
    {problemas.map((p) => (
      <li key={p}>{p}</li>
    ))}
  </ul>
);
