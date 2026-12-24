import type { UseQueryResult } from '@tanstack/react-query';
import { useEffect, useId, useRef, useState, type ReactNode } from 'react';
import { Alert } from '../../components/ui/Alert';
import { Button } from '../../components/ui/Button';
import { ConfirmDialog } from '../../components/ui/ConfirmDialog';
import { DataTable, Pagination, type Coluna } from '../../components/ui/DataTable';
import { ErrorState } from '../../components/ui/Estados';
import { Skeleton } from '../../components/ui/Skeleton';
import { mensagemDeErro } from '../../lib/erros';
import type { Pagina } from '../../lib/paginacao';
import { useRemoverItem } from './api';

type Item = { id: string; versao: number };

/** Presente só para quem pode alterar o inventário. */
type Edicao<T> = {
  sistemaId: string;
  colecao: 'tecnologias' | 'dependencias';
  rotuloAdicionar: string;
  nome: (item: T) => string;
  formulario: (p: {
    item: T | undefined;
    recarregar: () => Promise<T | undefined>;
    aoFechar: () => void;
    aoSalvar: () => void;
  }) => ReactNode;
};

type Props<T> = {
  titulo: string;
  descricao: string;
  vazio: string;
  consulta: UseQueryResult<Pagina<T>>;
  aoMudarPagina: (pagina: number) => void;
  colunas: Coluna<T>[];
  edicao?: Edicao<T> | undefined;
};

/** Seção da página do sistema com uma lista de itens e, se permitido, inclusão, edição e remoção. */
export function PainelItens<T extends Item>(p: Props<T>) {
  const { consulta, edicao } = p;
  const id = useId();
  const titulo = useRef<HTMLHeadingElement>(null);
  const [editando, definirEditando] = useState<{ item?: T } | null>(null);
  const [removendo, definirRemovendo] = useState<T | null>(null);
  const [aviso, definirAviso] = useState<string | null>(null);
  const removido = useRef(false);

  // O botão que abriu o diálogo sai da tela com a linha. Só depois de o diálogo modal fechar, na mesma
  // atualização, o título pode receber o foco.
  useEffect(() => {
    if (removendo || !removido.current) return;
    removido.current = false;
    titulo.current?.focus();
  }, [removendo]);

  const remover = useRemoverItem(edicao?.sistemaId ?? '', edicao?.colecao ?? 'tecnologias');

  const colunas = edicao
    ? [
        ...p.colunas,
        {
          titulo: 'Ações',
          celula: (item: T) => (
            <div className="-my-2 -ml-4 flex">
              <Button
                variante="sutil"
                aria-label={`Editar ${edicao.nome(item)}`}
                onClick={() => {
                  definirAviso(null);
                  definirEditando({ item });
                }}
              >
                Editar
              </Button>
              <Button
                variante="sutil"
                aria-label={`Remover ${edicao.nome(item)}`}
                onClick={() => {
                  definirAviso(null);
                  remover.reset();
                  definirRemovendo(item);
                }}
              >
                Remover
              </Button>
            </div>
          ),
        },
      ]
    : p.colunas;

  const recarregar = async (item: T | undefined) =>
    (await consulta.refetch()).data?.itens.find((i) => i.id === item?.id);

  return (
    <section aria-labelledby={id} className="mt-8">
      <div className="mb-3 flex flex-wrap items-end justify-between gap-3">
        <div>
          <h2 ref={titulo} id={id} tabIndex={-1} className="text-secao font-semibold">
            {p.titulo}
          </h2>
          <p className="text-texto-secundario">{p.descricao}</p>
        </div>
        {edicao && (
          <Button
            onClick={() => {
              definirAviso(null);
              definirEditando({});
            }}
          >
            {edicao.rotuloAdicionar}
          </Button>
        )}
      </div>
      {aviso && (
        <div className="mb-3">
          <Alert tom="sucesso">{aviso}</Alert>
        </div>
      )}
      {consulta.isPending && <Skeleton rotulo={`Carregando ${p.titulo.toLowerCase()}`} />}
      {consulta.isError && (
        <ErrorState
          titulo="Não foi possível carregar esta lista"
          erro={consulta.error}
          aoTentarNovamente={() => void consulta.refetch()}
        />
      )}
      {consulta.isSuccess && consulta.data.itens.length === 0 && (
        <div className="border-divisoria rounded-painel bg-superficie text-texto-secundario border p-4">
          {consulta.data.pagina === 0 ? (
            p.vazio
          ) : (
            <Button onClick={() => p.aoMudarPagina(0)}>Voltar à primeira página</Button>
          )}
        </div>
      )}
      {consulta.isSuccess && consulta.data.itens.length > 0 && (
        <DataTable
          legenda={`Lista de ${p.titulo.toLowerCase()}`}
          colunas={colunas}
          itens={consulta.data.itens}
          chave={(i) => i.id}
        />
      )}
      {consulta.isSuccess && consulta.data.totalPaginas > 1 && (
        <Pagination
          rotulo={`Paginação de ${p.titulo.toLowerCase()}`}
          pagina={consulta.data.pagina}
          totalPaginas={consulta.data.totalPaginas}
          totalItens={consulta.data.totalItens}
          aoMudar={p.aoMudarPagina}
        />
      )}
      {editando &&
        edicao?.formulario({
          item: editando.item,
          recarregar: () => recarregar(editando.item),
          aoFechar: () => definirEditando(null),
          aoSalvar: () => {
            definirAviso(editando.item ? 'Alterações salvas.' : 'Registro adicionado.');
            definirEditando(null);
          },
        })}
      {edicao && removendo && (
        <ConfirmDialog
          aberto
          titulo={`Remover ${edicao.nome(removendo)}?`}
          rotuloConfirmar="Remover"
          carregando={remover.isPending}
          erro={remover.isError ? mensagemDeErro(remover.error) : undefined}
          aoConfirmar={() =>
            remover.mutate(removendo, {
              onSuccess: () => {
                removido.current = true;
                definirRemovendo(null);
                definirAviso(`${edicao.nome(removendo)}: registro removido.`);
              },
            })
          }
          aoFechar={() => definirRemovendo(null)}
        >
          O registro deixará de fazer parte deste sistema.
        </ConfirmDialog>
      )}
    </section>
  );
}
