package br.unirio.cloudpath.inventory.domain;

/** Situação da avaliação criada mais recentemente (decisão D5). Derivada no banco, nunca gravada. */
public enum SituacaoAvaliacao {
    SEM_AVALIACAO,
    EM_RASCUNHO,
    AGUARDANDO_REVISAO,
    REVISADA
}
