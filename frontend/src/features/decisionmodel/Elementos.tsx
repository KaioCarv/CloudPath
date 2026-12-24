import { Link } from 'react-router';
import { Badge } from '../../components/ui/Badge';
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

export const VoltarAosModelos = () => (
  <Link to="/modelos" className="text-primaria-forte underline">
    Modelos de decisão
  </Link>
);

export const ListaDeProblemas = ({ problemas }: { problemas: string[] }) => (
  <ul aria-label="Problemas da árvore" className="mt-2 list-disc pl-5">
    {problemas.map((p) => (
      <li key={p}>{p}</li>
    ))}
  </ul>
);
