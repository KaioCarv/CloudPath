package br.unirio.cloudpath.inventory.domain;

/** Critérios da consulta ao inventário (RF05). Nulo não restringe. */
public record FiltroSistemas(String nome, Ambiente ambiente, Criticidade criticidade, SituacaoAvaliacao situacao) {}
