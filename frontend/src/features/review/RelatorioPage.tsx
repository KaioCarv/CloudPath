import type { ReactNode } from 'react';
import { useParams } from 'react-router';
import { Alert } from '../../components/ui/Alert';
import { Button } from '../../components/ui/Button';
import { DescriptionList } from '../../components/ui/DescriptionList';
import { PageHeader } from '../../components/ui/PageHeader';
import { mensagemDeErro } from '../../lib/erros';
import { formatarDataHora } from '../../lib/formato';
import type { Ativo } from '../assessment/api';
import { NomeDoSistema } from '../assessment/Elementos';
import { RespostasDoCaminho } from '../assessment/EvidenceBlock';
import { BlocoRecomendacao } from '../assessment/Recomendacao';
import { NaoInformado } from '../inventory/Elementos';
import { NOME_AMBIENTE, NOME_CRITICIDADE } from '../inventory/rotulos';
import { useBaixarRelatorio, type Relatorio } from './api';
import { ConsultaRelatorio, VoltarAAvaliacao } from './ConsultaRelatorio';
import {
  ApprovalStatus,
  ListaDeRevisoes,
  nomePreRequisito,
  Registro,
  Restricao,
  SituacaoPreRequisito,
} from './Elementos';

const TITULO = 'Relatório da avaliação';

function Secao({ id, titulo, children }: { id: string; titulo: string; children: ReactNode }) {
  return (
    <section aria-labelledby={id} className="mt-8">
      <h2 id={id} className="text-secao mb-3 break-after-avoid font-semibold">
        {titulo}
      </h2>
      {children}
    </section>
  );
}

const Lista = ({ itens }: { itens: string[] }) =>
  itens.length === 0 ? (
    <span className="text-texto-secundario">Nenhuma registrada</span>
  ) : (
    <ul className="list-disc pl-5">
      {itens.map((item, i) => (
        // Itens iguais são possíveis, e a lista não muda de ordem.
        <li key={`${i}-${item}`}>{item}</li>
      ))}
    </ul>
  );

const vinculos = (itens: Ativo['dependencias']) =>
  itens.map(
    (d) =>
      `${d.nome}: ${d.tipo}, criticidade ${NOME_CRITICIDADE[d.criticidade].toLowerCase()}. ${d.descricao}`,
  );

function DadosDoAtivo({ ativo }: { ativo: Ativo }) {
  return (
    <DescriptionList
      dados={[
        ['Nome', ativo.nome],
        ['Descrição', ativo.descricao],
        ['Arquitetura', ativo.arquitetura ?? <NaoInformado key="arquitetura" />],
        ['Ambiente', NOME_AMBIENTE[ativo.ambiente]],
        ['Criticidade', NOME_CRITICIDADE[ativo.criticidade]],
        [
          'Tecnologias',
          <Lista
            key="tecnologias"
            itens={ativo.tecnologias.map(
              (t) =>
                `${t.tipo}: ${[t.nome, t.versaoTecnologia].filter(Boolean).join(' ')}${t.evidencia ? `. Evidência: ${t.evidencia}` : ''}`,
            )}
          />,
        ],
        ['Depende de', <Lista key="dependencias" itens={vinculos(ativo.dependencias)} />],
        ['É necessário para', <Lista key="dependentes" itens={vinculos(ativo.dependentes)} />],
      ]}
    />
  );
}

function Conteudo({ relatorio }: { relatorio: Relatorio }) {
  const { avaliacao: a, aprovacao } = relatorio;
  const baixar = useBaixarRelatorio(a.id);
  const recomendada = a.recomendacao?.estrategia ?? '';
  return (
    <>
      <PageHeader
        titulo={TITULO}
        descricao={a.ativo.nome}
        acima={<VoltarAAvaliacao id={a.id} />}
        acoes={
          <div className="flex flex-wrap gap-2 print:hidden">
            <Button variante="primario" onClick={() => window.print()}>
              Imprimir ou salvar em PDF
            </Button>
            <Button carregando={baixar.isPending} onClick={() => baixar.mutate()}>
              Baixar JSON
            </Button>
          </div>
        }
      />
      {baixar.isError && (
        <div className="mb-4">
          <Alert tom="erro">{mensagemDeErro(baixar.error)}</Alert>
        </div>
      )}
      <DescriptionList
        dados={[
          ['Sistema', <NomeDoSistema key="sistema" sistema={a.sistema} />],
          ['Modelo de decisão', a.modelo.identificador],
          ['Autor', a.autor.nome],
          ['Início', formatarDataHora(a.criadaEm)],
          ['Conclusão', a.concluidaEm ? formatarDataHora(a.concluidaEm) : ''],
          ['Emissão do relatório', formatarDataHora(relatorio.emitidoEm)],
          ['Identificador', a.id],
        ]}
      />
      <div className="mt-8 break-inside-avoid">
        <BlocoRecomendacao
          rotulo="Recomendação do modelo"
          estrategia={recomendada}
          modelo={a.modelo.identificador}
          focar={false}
        >
          <p>{a.recomendacao?.justificativa}</p>
          <p className="text-texto-secundario">
            Resultado da árvore de decisão. A decisão é do gestor e consta da seção seguinte.
          </p>
        </BlocoRecomendacao>
      </div>
      <Secao id="revisao" titulo="Revisão do gestor">
        <div className="border-contorno rounded-painel bg-superficie flex flex-col gap-4 border p-4">
          <div>
            <ApprovalStatus situacao={aprovacao.situacao} />
          </div>
          {aprovacao.revisoes.length === 0 ? (
            <p>Nenhuma revisão registrada até a emissão deste relatório.</p>
          ) : (
            <ListaDeRevisoes revisoes={aprovacao.revisoes} recomendada={recomendada} />
          )}
        </div>
      </Secao>
      <Secao id="pre-requisitos" titulo="Restrições e pré-requisitos">
        <Restricao restricao={a.restricao} />
        <ul className="border-divisoria rounded-painel bg-superficie divide-divisoria mt-3 divide-y border">
          {aprovacao.preRequisitos.map((p) => (
            <li key={p.tipo} className="break-inside-avoid px-4 py-3">
              <h3 className="flex flex-wrap items-center gap-2 font-medium">
                {nomePreRequisito(p)} <SituacaoPreRequisito item={p} />
              </h3>
              {p.registros.map((r, i) => (
                <div key={r.registradoEm}>
                  {i === 1 && (
                    <p className="text-texto-secundario mt-3 font-medium">Registros anteriores</p>
                  )}
                  <Registro registro={r} />
                </div>
              ))}
            </li>
          ))}
        </ul>
      </Secao>
      <RespostasDoCaminho caminho={a.resultado.caminho} />
      <Secao id="ativo" titulo="Sistema na data da conclusão">
        <DadosDoAtivo ativo={a.ativo} />
      </Secao>
    </>
  );
}

/** RF13 e D6: página para imprimir ou salvar em PDF, e o mesmo conteúdo em JSON. */
export function RelatorioPage() {
  const { id = '' } = useParams();
  return (
    <ConsultaRelatorio id={id} titulo={TITULO}>
      {(relatorio) => <Conteudo relatorio={relatorio} />}
    </ConsultaRelatorio>
  );
}
