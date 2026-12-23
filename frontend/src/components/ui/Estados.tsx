import type { ReactNode } from 'react';
import { ApiError } from '../../lib/api';
import { Button } from './Button';

type EmptyProps = { titulo: string; children?: ReactNode };

export function EmptyState({ titulo, children }: EmptyProps) {
  return (
    <div className="border-divisoria rounded-painel bg-superficie border px-6 py-12 text-center">
      <p className="text-secao font-semibold">{titulo}</p>
      {children && <div className="text-texto-secundario mt-1">{children}</div>}
    </div>
  );
}

type ErrorProps = { titulo: string; erro: unknown; aoTentarNovamente?: () => void };

export function ErrorState({ titulo, erro, aoTentarNovamente }: ErrorProps) {
  const mensagem = erro instanceof ApiError ? erro.message : 'Ocorreu um erro inesperado.';
  const correlacao = erro instanceof ApiError ? erro.correlacaoId : null;
  return (
    <div role="alert" className="border-erro rounded-painel bg-erro-suave border px-6 py-8">
      <p className="text-erro text-secao font-semibold">{titulo}</p>
      <p className="mt-1">{mensagem}</p>
      {correlacao && (
        <p className="text-texto-secundario text-pequeno mt-2 break-all">
          Código para suporte: {correlacao}
        </p>
      )}
      {aoTentarNovamente && (
        <Button className="mt-4" onClick={aoTentarNovamente}>
          Tentar novamente
        </Button>
      )}
    </div>
  );
}
