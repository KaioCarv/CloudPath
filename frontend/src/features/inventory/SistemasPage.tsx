import { useState } from 'react';
import { Link, useLocation, useSearchParams } from 'react-router';
import type { z } from 'zod';
import { Alert } from '../../components/ui/Alert';
import { estiloBotao } from '../../components/ui/Button';
import { DataTable, Pagination, type Coluna } from '../../components/ui/DataTable';
import { EmptyState, ErrorState } from '../../components/ui/Estados';
import { FilterBar } from '../../components/ui/FilterBar';
import { FormField } from '../../components/ui/FormField';
import { PageHeader } from '../../components/ui/PageHeader';
import { Select } from '../../components/ui/Select';
import { Skeleton } from '../../components/ui/Skeleton';
import { lerPagina } from '../../lib/paginacao';
import { useTemPerfil } from '../identity/api';
import {
  esquemaAmbiente,
  esquemaCriticidade,
  esquemaSituacao,
  useSistemas,
  type Filtros,
  type SistemaResumo,
} from './api';
import { LinkSistema, SituacaoAvaliacao } from './Elementos';
import { NOME_AMBIENTE, NOME_CRITICIDADE, NOME_SITUACAO, opcoes } from './rotulos';

const COLUNAS: Coluna<SistemaResumo>[] = [
  { titulo: 'Nome', celula: (s) => <LinkSistema sistema={s} /> },
  { titulo: 'Ambiente', celula: (s) => NOME_AMBIENTE[s.ambiente] },
  { titulo: 'Criticidade', celula: (s) => NOME_CRITICIDADE[s.criticidade] },
  { titulo: 'Avaliação', celula: (s) => <SituacaoAvaliacao situacao={s.situacao} /> },
];

const SEM_FILTROS: Filtros = { nome: '', ambiente: '', criticidade: '', situacao: '' };

/** Valor desconhecido na URL é ignorado, em vez de gerar erro na API. */
function lerFiltros(p: URLSearchParams): Filtros {
  const ler = <T extends string>(esquema: z.ZodType<T>, nome: string): T | '' =>
    esquema.safeParse(p.get(nome)).data ?? '';
  return {
    nome: (p.get('nome') ?? '').trim().slice(0, 160),
    ambiente: ler(esquemaAmbiente, 'ambiente'),
    criticidade: ler(esquemaCriticidade, 'criticidade'),
    situacao: ler(esquemaSituacao, 'situacao'),
  };
}

const paraUrl = (filtros: Filtros, pagina = 0) => ({
  ...Object.fromEntries(Object.entries(filtros).filter(([, valor]) => valor.trim() !== '')),
  ...(pagina > 0 && { pagina: String(pagina + 1) }),
});

type PropsFiltro = { aplicados: Filtros; aoAplicar: (filtros: Filtros) => void };

function FiltrosInventario({ aplicados, aoAplicar }: PropsFiltro) {
  const chave = JSON.stringify(aplicados);
  const [anterior, definirAnterior] = useState(chave);
  const [filtros, definirFiltros] = useState(aplicados);
  // Acompanha a URL quando ela muda por fora, como no botão Voltar.
  if (anterior !== chave) {
    definirAnterior(chave);
    definirFiltros(aplicados);
  }
  const mudar = (campo: keyof Filtros) => (e: { target: { value: string } }) =>
    definirFiltros((atual) => ({ ...atual, [campo]: e.target.value }));

  return (
    <FilterBar
      rotulo="Filtrar inventário"
      filtrado={chave !== JSON.stringify(SEM_FILTROS)}
      aoFiltrar={() => aoAplicar(filtros)}
      aoLimpar={() => aoAplicar(SEM_FILTROS)}
    >
      <FormField
        rotulo="Nome"
        type="search"
        maxLength={160}
        value={filtros.nome}
        onChange={mudar('nome')}
      />
      <Select
        rotulo="Ambiente"
        vazio="Todos"
        opcoes={opcoes(NOME_AMBIENTE)}
        value={filtros.ambiente}
        onChange={mudar('ambiente')}
      />
      <Select
        rotulo="Criticidade"
        vazio="Todas"
        opcoes={opcoes(NOME_CRITICIDADE)}
        value={filtros.criticidade}
        onChange={mudar('criticidade')}
      />
      <Select
        rotulo="Avaliação"
        vazio="Todas"
        opcoes={opcoes(NOME_SITUACAO)}
        value={filtros.situacao}
        onChange={mudar('situacao')}
      />
    </FilterBar>
  );
}

function SemResultados({ filtrado, pagina }: { filtrado: boolean; pagina: number }) {
  const podeCadastrar = useTemPerfil('ANALISTA');
  if (filtrado) {
    return (
      <EmptyState titulo="Nenhum sistema corresponde aos filtros">
        Altere os critérios ou limpe os filtros.
      </EmptyState>
    );
  }
  if (pagina > 0) {
    return (
      <EmptyState titulo="Nenhum sistema nesta página">
        <Link to="/sistemas" className="text-primaria-forte underline">
          Voltar à primeira página
        </Link>
      </EmptyState>
    );
  }
  return (
    <EmptyState titulo="Nenhum sistema cadastrado">
      {podeCadastrar
        ? 'Use “Novo sistema” para começar o inventário.'
        : 'Os sistemas aparecerão aqui quando forem cadastrados por um analista.'}
    </EmptyState>
  );
}

export function SistemasPage() {
  const [parametros, definirParametros] = useSearchParams();
  const estado = useLocation().state as { excluido?: string } | null;
  const podeCadastrar = useTemPerfil('ANALISTA');
  const filtros = lerFiltros(parametros);
  const pagina = lerPagina(parametros.get('pagina'));
  const consulta = useSistemas(filtros, pagina);
  const filtrado = Object.values(filtros).some((valor) => valor !== '');

  return (
    <>
      <PageHeader
        titulo="Inventário"
        descricao="Sistemas da sua organização."
        acoes={
          podeCadastrar && (
            <Link to="/sistemas/novo" className={estiloBotao('primario')}>
              Novo sistema
            </Link>
          )
        }
      />
      {estado?.excluido && (
        <div className="mb-4">
          <Alert tom="sucesso">{estado.excluido} foi excluído do inventário.</Alert>
        </div>
      )}
      <FiltrosInventario
        aplicados={filtros}
        aoAplicar={(novos) => definirParametros(paraUrl(novos))}
      />
      {consulta.isPending && <Skeleton linhas={5} rotulo="Carregando inventário" />}
      {consulta.isError && (
        <ErrorState
          titulo="Não foi possível carregar o inventário"
          erro={consulta.error}
          aoTentarNovamente={() => void consulta.refetch()}
        />
      )}
      {consulta.isSuccess && consulta.data.itens.length === 0 && (
        <div role="status">
          <SemResultados filtrado={filtrado} pagina={pagina} />
        </div>
      )}
      {consulta.isSuccess && consulta.data.itens.length > 0 && (
        <>
          <DataTable
            legenda="Sistemas do inventário"
            colunas={COLUNAS}
            itens={consulta.data.itens}
            chave={(s) => s.id}
          />
          <Pagination
            pagina={consulta.data.pagina}
            totalPaginas={consulta.data.totalPaginas}
            totalItens={consulta.data.totalItens}
            aoMudar={(p) => definirParametros(paraUrl(filtros, p))}
          />
        </>
      )}
    </>
  );
}
