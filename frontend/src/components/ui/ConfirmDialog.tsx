import type { ReactNode } from 'react';
import { Alert } from './Alert';
import { Button } from './Button';
import { Dialog } from './Dialog';

type Props = {
  aberto: boolean;
  titulo: string;
  children: ReactNode;
  rotuloConfirmar: string;
  carregando: boolean;
  erro?: ReactNode;
  aoConfirmar: () => void;
  aoFechar: () => void;
};

export function ConfirmDialog(p: Props) {
  if (!p.aberto) return null;
  return (
    <Dialog titulo={p.titulo} descricao={p.children} aoFechar={p.aoFechar}>
      {p.erro && <Alert tom="erro">{p.erro}</Alert>}
      <div className="mt-6 flex flex-wrap justify-end gap-2">
        <Button onClick={p.aoFechar}>Cancelar</Button>
        <Button variante="perigo" carregando={p.carregando} onClick={p.aoConfirmar}>
          {p.rotuloConfirmar}
        </Button>
      </div>
    </Dialog>
  );
}
