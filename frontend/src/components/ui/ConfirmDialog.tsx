import { useEffect, useId, useRef, type ReactNode } from 'react';
import { Alert } from './Alert';
import { Button } from './Button';

type Props = {
  aberto: boolean;
  titulo: string;
  children: ReactNode;
  rotuloConfirmar: string;
  carregando: boolean;
  erro?: string | undefined;
  aoConfirmar: () => void;
  aoFechar: () => void;
};

/** Usa o <dialog> nativo, que prende o foco, fecha com Esc e devolve o foco a quem o abriu. */
export function ConfirmDialog(p: Props) {
  const dialogo = useRef<HTMLDialogElement>(null);
  const id = useId();

  useEffect(() => {
    if (p.aberto && !dialogo.current?.open) dialogo.current?.showModal();
    if (!p.aberto && dialogo.current?.open) dialogo.current.close();
  }, [p.aberto]);

  return (
    <dialog
      ref={dialogo}
      aria-labelledby={`${id}-titulo`}
      aria-describedby={`${id}-texto`}
      onClose={p.aoFechar}
      className="bg-superficie rounded-painel shadow-flutuante m-auto w-[min(28rem,calc(100vw-2rem))] p-6"
    >
      <h2 id={`${id}-titulo`} className="text-secao font-semibold break-words">
        {p.titulo}
      </h2>
      <div id={`${id}-texto`} className="text-texto-secundario mt-2">
        {p.children}
      </div>
      {p.erro && (
        <div className="mt-4">
          <Alert tom="erro">{p.erro}</Alert>
        </div>
      )}
      <div className="mt-6 flex flex-wrap justify-end gap-2">
        <Button onClick={() => dialogo.current?.close()}>Cancelar</Button>
        <Button variante="perigo" carregando={p.carregando} onClick={p.aoConfirmar}>
          {p.rotuloConfirmar}
        </Button>
      </div>
    </dialog>
  );
}
