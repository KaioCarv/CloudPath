package br.unirio.cloudpath.review.domain;

/** Derivada da última revisão e dos pré-requisitos. Nunca gravada. */
public enum SituacaoAprovacao {
    AGUARDANDO_REVISAO,
    /** Falta pré-requisito para confirmar a recomendação. Divergir pode continuar possível. */
    BLOQUEADA,
    CONFIRMADA,
    DIVERGENTE
}
