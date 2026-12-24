package br.unirio.cloudpath.review.domain;

import java.util.UUID;

/** Quem registrou uma revisão ou um pré-requisito. */
public record Responsavel(UUID id, String nome) {}
