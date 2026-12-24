import { useEffect, useRef, useState, type ReactNode } from 'react';
import { Link, useLocation, useParams } from 'react-router';
import { Alert } from '../../components/ui/Alert';
import { Badge } from '../../components/ui/Badge';
import { Button, estiloBotao } from '../../components/ui/Button';
import { ConfirmDialog } from '../../components/ui/ConfirmDialog';
import { DataTable, type Coluna } from '../../components/ui/DataTable';
import { DescriptionList } from '../../components/ui/DescriptionList';
import { PageHeader } from '../../components/ui/PageHeader';
import { mensagemDeErro } from '../../lib/erros';
import { formatarDataHora } from '../../lib/formato';
import { useTemPerfil } from '../identity/api';
import {
  problemasDoErro,
  usePublicarModelo,
  useValidarModelo,
  type Arvore,
  type Criterio,
  type Modelo,
} from './api';
import { ConsultaModelo } from './ConsultaModelo';
import { LinkModelo, ListaDeProblemas, Status, VoltarAosModelos } from './Elementos';
import { NOME_ESTRATEGIA } from './rotulos';

const AVISOS = {
  criado: 'Rascunho criado com uma cópia da árvore de base.',
  salvo: 'Alterações salvas.',
};

function Destino({ codigo }: { codigo: string | null }) {
  if (codigo === null) return <span className="text-texto-secundario">Não definido</span>;
  const estrategia = NOME_ESTRATEGIA[codigo];
  return estrategia ? <strong className="font-semibold">{estrategia}</strong> : codigo;
}

function TabelaDaArvore({ arvore }: { arvore: Arvore }) {
  const colunas: Coluna<Criterio>[] = [
    {
      titulo: 'Critério',
      celula: (c) => (
        <div className="min-w-28 break-words">
          <span className="font-medium">{c.codigo}</span>{' '}
          <span className="text-texto-secundario">{c.dimensao}</span>{' '}
          {c.codigo === arvore.inicial && <Badge>Início</Badge>}
          <p>{c.pergunta}</p>
        </div>
      ),
    },
    { titulo: 'Se sim', celula: (c) => <Destino codigo={c.sim} /> },
    { titulo: 'Se não', celula: (c) => <Destino codigo={c.nao} /> },
  ];
  return (
    <section aria-labelledby="arvore" className="mt-8">
      <h2 id="arvore" className="text-secao font-semibold">
        Árvore de decisão
      </h2>
      <p className="text-texto-secundario mb-3">
        Cada resposta leva a outro critério ou, em negrito, à estratégia. Uma resposta desconhecida
        interrompe o caminho.
      </p>
      {arvore.criterios.length > 0 ? (
        <DataTable
          legenda="Critérios da árvore de decisão"
          colunas={colunas}
          itens={arvore.criterios}
          chave={(c) => c.codigo}
        />
      ) : (
        <p>Nenhum critério definido.</p>
      )}
    </section>
  );
}

function ResultadoDaValidacao({ validar }: { validar: ReturnType<typeof useValidarModelo> }) {
  if (validar.isError) return <Alert tom="erro">{mensagemDeErro(validar.error)}</Alert>;
  if (!validar.isSuccess) return null;
  if (validar.data.valido) {
    return <Alert tom="sucesso">A árvore está completa e pode ser publicada.</Alert>;
  }
  return (
    <Alert tom="alerta">
      <p>Corrija a árvore antes de publicar:</p>
      <ListaDeProblemas problemas={validar.data.problemas.map((p) => p.mensagem)} />
    </Alert>
  );
}

function Detalhe({ modelo }: { modelo: Modelo }) {
  const estado = useLocation().state as { aviso?: keyof typeof AVISOS } | null;
  const administra = useTemPerfil('ADMINISTRADOR');
  const validar = useValidarModelo(modelo.id);
  const publicar = usePublicarModelo(modelo.id);
  // Versão que a pessoa viu ao pedir a publicação: não muda se os dados forem recarregados.
  const [publicando, definirPublicando] = useState<number | null>(null);
  const avisos = useRef<HTMLDivElement>(null);
  // O botão que abriu o diálogo deixa de existir com a publicação.
  const publicado = publicar.isSuccess && publicando === null;
  useEffect(() => {
    if (publicado) avisos.current?.focus();
  }, [publicado]);

  const rascunho = modelo.status === 'RASCUNHO';
  const problemas = problemasDoErro(publicar.error);

  return (
    <>
      <PageHeader
        titulo={modelo.identificador}
        acima={<VoltarAosModelos />}
        acoes={
          administra &&
          (rascunho ? (
            <>
              <Link to={`/modelos/${modelo.id}/editar`} className={estiloBotao()}>
                Editar
              </Link>
              <Button carregando={validar.isPending} onClick={() => validar.mutate(modelo.versao)}>
                Validar
              </Button>
              <Button
                variante="primario"
                onClick={() => {
                  publicar.reset();
                  definirPublicando(modelo.versao);
                }}
              >
                Publicar
              </Button>
            </>
          ) : (
            <Link to={`/modelos/novo?base=${modelo.id}`} className={estiloBotao()}>
              Criar versão a partir desta
            </Link>
          ))
        }
      />
      <div ref={avisos} tabIndex={-1} className="mb-4 flex flex-col gap-3 empty:hidden">
        {publicar.isSuccess && (
          <Alert tom="sucesso">
            Modelo publicado. A partir de agora, ele não pode ser alterado.
          </Alert>
        )}
        {estado?.aviso && rascunho && <Alert tom="sucesso">{AVISOS[estado.aviso]}</Alert>}
        {rascunho && validar.variables === modelo.versao && (
          <ResultadoDaValidacao validar={validar} />
        )}
      </div>
      <DescriptionList
        dados={[
          ['Situação', <Status key="status" status={modelo.status} />],
          [
            'Origem',
            modelo.global ? 'CloudPath, comum a todas as organizações' : 'Sua organização',
          ],
          ...(modelo.base
            ? [
                ['Baseado em', <LinkModelo key="base" modelo={modelo.base} />] as [
                  string,
                  ReactNode,
                ],
              ]
            : []),
          ['Descrição', modelo.descricao],
          modelo.publicadoEm
            ? ['Publicação', formatarDataHora(modelo.publicadoEm)]
            : ['Última alteração', formatarDataHora(modelo.atualizadoEm)],
        ]}
      />
      <TabelaDaArvore arvore={modelo.arvore} />
      <ConfirmDialog
        aberto={publicando !== null}
        titulo={`Publicar ${modelo.identificador}?`}
        rotuloConfirmar="Publicar"
        carregando={publicar.isPending}
        erro={
          publicar.isError && (
            <>
              <p>{mensagemDeErro(publicar.error)}</p>
              {problemas.length > 0 && <ListaDeProblemas problemas={problemas} />}
            </>
          )
        }
        aoConfirmar={() => {
          if (publicando === null) return;
          publicar.mutate(publicando, { onSuccess: () => definirPublicando(null) });
        }}
        aoFechar={() => definirPublicando(null)}
      >
        O modelo publicado fica disponível para as avaliações da organização e não pode mais ser
        alterado nem excluído. Para mudar a árvore depois, será preciso criar outra versão.
      </ConfirmDialog>
    </>
  );
}

export function ModeloPage() {
  const { id = '' } = useParams();
  return (
    <ConsultaModelo id={id}>
      {(modelo) => <Detalhe key={modelo.id} modelo={modelo} />}
    </ConsultaModelo>
  );
}
