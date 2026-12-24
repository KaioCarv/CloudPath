import type { CriterioRespondido } from './api';
import { NOME_VALOR } from './rotulos';

export function RespostasDoCaminho({ caminho }: { caminho: CriterioRespondido[] }) {
  return (
    <section aria-labelledby="respostas" className="mt-8">
      <h2 id="respostas" className="text-secao mb-3 font-semibold">
        Respostas do caminho
      </h2>
      {caminho.length === 0 ? (
        <p className="text-texto-secundario">Nenhum critério respondido.</p>
      ) : (
        <ol className="border-divisoria rounded-painel bg-superficie divide-divisoria divide-y border">
          {caminho.map((c) => (
            <EvidenceBlock key={c.criterio} resposta={c} />
          ))}
        </ol>
      )}
    </section>
  );
}

/** Resposta a um critério, para leitura: pergunta, valor e o que a sustenta. */
function EvidenceBlock({ resposta: r }: { resposta: CriterioRespondido }) {
  return (
    <li className="break-inside-avoid px-4 py-3">
      <p className="text-texto-secundario text-pequeno">
        {r.criterio} · {r.dimensao}
      </p>
      <p>
        {r.pergunta} <strong className="font-semibold">{NOME_VALOR[r.resposta]}</strong>
      </p>
      {r.justificativa && (
        <p className="mt-1 break-words whitespace-pre-line">
          <span className="text-texto-secundario">Justificativa: </span>
          {r.justificativa}
        </p>
      )}
      {r.evidencia && (
        <p className="mt-1 break-words whitespace-pre-line">
          <span className="text-texto-secundario">Evidência: </span>
          {r.evidencia}
        </p>
      )}
      {!r.justificativa && !r.evidencia && (
        <p className="text-texto-secundario mt-1">Sem justificativa ou evidência.</p>
      )}
    </li>
  );
}
