import { ArrowLeft } from 'lucide-react';
import { Link } from 'react-router';
import { estiloBotao } from './Button';

type Props = { para: string; destino: string };

/** Retorno à página de origem, no topo. É um link, com aparência de botão; o destino é lido por leitor de tela. */
export const BotaoVoltar = ({ para, destino }: Props) => (
  <Link to={para} className={estiloBotao()}>
    <ArrowLeft className="size-4" aria-hidden="true" />
    <span>
      Voltar <span className="sr-only">para {destino}</span>
    </span>
  </Link>
);
