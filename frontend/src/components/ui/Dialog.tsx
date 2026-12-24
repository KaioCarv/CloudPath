import clsx from 'clsx';
import { useEffect, useId, useRef, type ReactNode } from 'react';

type Props = {
  titulo: string;
  descricao?: ReactNode;
  className?: string;
  /** Chamado ao fechar com Esc. Deve desmontar o diálogo. */
  aoFechar: () => void;
  children: ReactNode;
};

/**
 * Aberto enquanto estiver montado. Usa o <dialog> nativo, que prende o foco e fecha com Esc. O foco
 * volta a quem o abriu, também quando o diálogo é desmontado sem ter sido fechado antes.
 */
export function Dialog({ titulo, descricao, className, aoFechar, children }: Props) {
  const dialogo = useRef<HTMLDialogElement>(null);
  const id = useId();

  useEffect(() => {
    const elemento = dialogo.current;
    const origem = document.activeElement;
    if (!elemento?.open) elemento?.showModal();
    return () => {
      elemento?.close();
      if (origem instanceof HTMLElement && origem.isConnected) origem.focus();
    };
  }, []);

  return (
    <dialog
      ref={dialogo}
      aria-labelledby={`${id}-titulo`}
      aria-describedby={descricao ? `${id}-texto` : undefined}
      onClose={(e) => {
        // O evento é assíncrono: em StrictMode, chega depois de o diálogo ter sido reaberto.
        if (!e.currentTarget.open) aoFechar();
      }}
      className={clsx(
        'bg-superficie rounded-painel shadow-flutuante m-auto max-h-[calc(100dvh-2rem)] overflow-y-auto p-4 sm:p-6',
        className ?? 'w-[min(28rem,calc(100vw-2rem))]',
      )}
    >
      <h2 id={`${id}-titulo`} className="text-secao font-semibold break-words">
        {titulo}
      </h2>
      {descricao && (
        <div id={`${id}-texto`} className="text-texto-secundario mt-2">
          {descricao}
        </div>
      )}
      <div className="mt-4">{children}</div>
    </dialog>
  );
}
