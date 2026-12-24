import { useParams, useSearchParams } from 'react-router';
import { Badge } from '../../components/ui/Badge';
import { DataTable, type Coluna } from '../../components/ui/DataTable';
import { DescriptionList } from '../../components/ui/DescriptionList';
import { EmptyState, ErrorState } from '../../components/ui/Estados';
import { PageHeader } from '../../components/ui/PageHeader';
import { Select } from '../../components/ui/Select';
import { Skeleton } from '../../components/ui/Skeleton';
import { formatarDataHora } from '../../lib/formato';
import { useAvaliacoes, type Avaliacao } from '../assessment/api';
import { LinkAvaliacao } from '../assessment/Elementos';
import { useRelatorio, type Relatorio } from './api';
import { comparar, type Linha } from './comparacao';
import { ConsultaRelatorio, VoltarAAvaliacao } from './ConsultaRelatorio';

const TITULO = 'Comparar avaliações';

// Larguras e texto menores em tela estreita, para A e B caberem lado a lado sem rolagem.
const Valor = ({ children }: { children: string }) => (
  <div className="max-sm:text-pequeno min-w-20 wrap-anywhere whitespace-pre-line">{children}</div>
);

const COLUNAS: Coluna<Linha>[] = [
  {
    titulo: 'Item',
    celula: (l) => (
      <div className="max-sm:text-pequeno">
        {l.item}
        {l.detalhe && <div className="text-texto-secundario text-pequeno">{l.detalhe}</div>}
        <div className="mt-1">
          {l.a === l.b ? (
            <span className="text-texto-secundario text-pequeno">Igual</span>
          ) : (
            <Badge tom="alerta">Diferente</Badge>
          )}
        </div>
      </div>
    ),
  },
  { titulo: 'Avaliação A', celula: (l) => <Valor>{l.a}</Valor> },
  { titulo: 'Avaliação B', celula: (l) => <Valor>{l.b}</Valor> },
];

const identificar = (a: Avaliacao) => (
  <>
    <LinkAvaliacao id={a.id}>
      {`Concluída em ${a.concluidaEm ? formatarDataHora(a.concluidaEm) : ''}`}
    </LinkAvaliacao>
    , por {a.autor.nome}
  </>
);

function Tabela({ id, titulo, linhas }: { id: string; titulo: string; linhas: Linha[] }) {
  return (
    <section aria-labelledby={id} className="mt-8">
      <h2 id={id} className="text-secao mb-3 font-semibold">
        {titulo}
      </h2>
      <DataTable
        legenda={`Comparação: ${titulo.toLowerCase()}`}
        colunas={COLUNAS}
        itens={linhas}
        chave={(l) => l.item}
      />
    </section>
  );
}

function Resultado({ a, outra }: { a: Relatorio; outra: string }) {
  const consulta = useRelatorio(outra);
  if (consulta.isPending) return <Skeleton linhas={5} rotulo="Carregando a outra avaliação" />;
  if (consulta.isError) {
    return (
      <ErrorState
        titulo="Não foi possível carregar a outra avaliação"
        erro={consulta.error}
        aoTentarNovamente={() => void consulta.refetch()}
      />
    );
  }
  const linhas = comparar(a, consulta.data);
  return (
    <>
      <DescriptionList
        dados={[
          ['Avaliação A', identificar(a.avaliacao)],
          ['Avaliação B', identificar(consulta.data.avaliacao)],
        ]}
      />
      <Tabela id="resultado" titulo="Resultado" linhas={linhas.resultado} />
      <Tabela id="respostas" titulo="Respostas" linhas={linhas.criterios} />
      <Tabela id="sistema" titulo="Sistema na conclusão" linhas={linhas.sistema} />
    </>
  );
}

function Conteudo({ relatorio }: { relatorio: Relatorio }) {
  const { avaliacao: a } = relatorio;
  const [parametros, definirParametros] = useSearchParams();
  const consulta = useAvaliacoes({ sistemaId: a.sistema.id, status: 'CONCLUIDA' }, 0, 100);
  // Só avaliações do mesmo sistema são oferecidas; um endereço com outra é ignorado.
  const outras = consulta.data?.itens.filter((o) => o.id !== a.id) ?? [];
  const escolhida = outras.find((o) => o.id === parametros.get('com')) ?? outras[0];
  return (
    <>
      <PageHeader
        titulo={TITULO}
        descricao={a.sistema.nome}
        acima={<VoltarAAvaliacao id={a.id} />}
      />
      {consulta.isPending && <Skeleton rotulo="Carregando avaliações do sistema" />}
      {consulta.isError && (
        <ErrorState
          titulo="Não foi possível carregar as avaliações do sistema"
          erro={consulta.error}
          aoTentarNovamente={() => void consulta.refetch()}
        />
      )}
      {consulta.isSuccess && !escolhida && (
        <EmptyState titulo="Não há com o que comparar">
          Esta é a única avaliação concluída deste sistema.
        </EmptyState>
      )}
      {escolhida && (
        <>
          <div className="mb-4 max-w-xl">
            <Select
              rotulo="Comparar com"
              vazio="Mais recente"
              opcoes={outras.map((o) => ({
                valor: o.id,
                rotulo: `${o.concluidaEm ? formatarDataHora(o.concluidaEm) : ''} · ${o.modelo.identificador} · ${o.autor.nome}`,
              }))}
              value={escolhida.id}
              onChange={(e) =>
                definirParametros(e.target.value ? { com: e.target.value } : {}, { replace: true })
              }
            />
          </div>
          <Resultado key={escolhida.id} a={relatorio} outra={escolhida.id} />
        </>
      )}
    </>
  );
}

/** RF11: compara duas avaliações concluídas do mesmo sistema. */
export function CompararPage() {
  const { id = '' } = useParams();
  return (
    <ConsultaRelatorio key={id} id={id} titulo={TITULO}>
      {(relatorio) => <Conteudo relatorio={relatorio} />}
    </ConsultaRelatorio>
  );
}
