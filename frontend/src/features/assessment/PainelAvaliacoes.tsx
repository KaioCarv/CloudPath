import { useId, useState } from 'react';
import { useNavigate } from 'react-router';
import { Alert } from '../../components/ui/Alert';
import { Button } from '../../components/ui/Button';
import type { Coluna } from '../../components/ui/DataTable';
import { Dialog } from '../../components/ui/Dialog';
import { ErrorState } from '../../components/ui/Estados';
import { ListaPaginada } from '../../components/ui/ListaPaginada';
import { Select } from '../../components/ui/Select';
import { Skeleton } from '../../components/ui/Skeleton';
import { mensagemDeErro } from '../../lib/erros';
import { formatarDataHora } from '../../lib/formato';
import { useModelos, type ModeloResumo } from '../decisionmodel/api';
import { SituacaoAvaliacao } from '../inventory/Elementos';
import { useAvaliacoesDoSistema, useCriarAvaliacao, type AvaliacaoResumo } from './api';
import { LinkAvaliacao } from './Elementos';

type Sistema = { id: string; nome: string };

const COLUNAS: Coluna<AvaliacaoResumo>[] = [
  {
    titulo: 'Início',
    celula: (a) => <LinkAvaliacao id={a.id}>{formatarDataHora(a.criadaEm)}</LinkAvaliacao>,
  },
  { titulo: 'Situação', celula: (a) => <SituacaoAvaliacao situacao={a.situacao} /> },
  { titulo: 'Modelo', celula: (a) => a.modelo.identificador },
  { titulo: 'Autor', celula: (a) => a.autor.nome },
];

function Formulario({
  sistema,
  modelos,
  aoFechar,
}: {
  sistema: Sistema;
  modelos: ModeloResumo[];
  aoFechar: () => void;
}) {
  const criar = useCriarAvaliacao(sistema.id);
  const navegar = useNavigate();
  const unico = modelos.length === 1 ? modelos[0]?.id : undefined;
  const [modelo, definirModelo] = useState(unico ?? '');
  const [tentou, definirTentou] = useState(false);

  return (
    <form
      noValidate
      className="flex flex-col gap-5"
      onSubmit={(e) => {
        e.preventDefault();
        definirTentou(true);
        if (!modelo) return;
        criar.mutate(modelo, { onSuccess: (a) => void navegar(`/avaliacoes/${a.id}`) });
      }}
    >
      {criar.isError && <Alert tom="erro">{mensagemDeErro(criar.error)}</Alert>}
      <Select
        rotulo="Versão do modelo"
        dica="Não pode ser trocada depois. Só versões publicadas aparecem aqui."
        vazio="Selecione"
        opcoes={modelos.map((m) => ({ valor: m.id, rotulo: m.identificador }))}
        erro={tentou && !modelo ? 'Escolha a versão do modelo.' : undefined}
        value={modelo}
        onChange={(e) => definirModelo(e.target.value)}
      />
      <div className="flex flex-wrap justify-end gap-2">
        <Button onClick={aoFechar}>Cancelar</Button>
        <Button type="submit" variante="primario" carregando={criar.isPending}>
          Iniciar avaliação
        </Button>
      </div>
    </form>
  );
}

function NovaAvaliacao({ sistema, aoFechar }: { sistema: Sistema; aoFechar: () => void }) {
  const modelos = useModelos({ status: 'PUBLICADO' }, 0, 100);
  return (
    <Dialog
      titulo={`Avaliar ${sistema.nome}`}
      descricao="Você será o autor. Só você poderá responder e concluir esta avaliação; as demais pessoas poderão consultá-la."
      aoFechar={aoFechar}
    >
      {modelos.isPending && <Skeleton rotulo="Carregando versões do modelo" />}
      {modelos.isError && (
        <ErrorState
          titulo="Não foi possível carregar as versões do modelo"
          erro={modelos.error}
          aoTentarNovamente={() => void modelos.refetch()}
        />
      )}
      {modelos.isSuccess && (
        <Formulario sistema={sistema} modelos={modelos.data.itens} aoFechar={aoFechar} />
      )}
    </Dialog>
  );
}

/** Seção da página do sistema com as avaliações dele e o início de uma nova. */
export function PainelAvaliacoes({ sistema, editavel }: { sistema: Sistema; editavel: boolean }) {
  const id = useId();
  const [pagina, definirPagina] = useState(0);
  const [criando, definirCriando] = useState(false);
  const consulta = useAvaliacoesDoSistema(sistema.id, pagina);
  return (
    <section aria-labelledby={id} className="mt-8">
      <div className="mb-3 flex flex-wrap items-end justify-between gap-3">
        <div>
          <h2 id={id} className="text-secao font-semibold">
            Avaliações
          </h2>
          <p className="text-texto-secundario">
            Aplicações do modelo de decisão a este sistema, da mais recente à mais antiga.
          </p>
        </div>
        {editavel && <Button onClick={() => definirCriando(true)}>Nova avaliação</Button>}
      </div>
      <ListaPaginada
        nome="Avaliações"
        vazio="Este sistema ainda não foi avaliado."
        consulta={consulta}
        colunas={COLUNAS}
        aoMudarPagina={definirPagina}
      />
      {criando && <NovaAvaliacao sistema={sistema} aoFechar={() => definirCriando(false)} />}
    </section>
  );
}
