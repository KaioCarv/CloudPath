package br.unirio.cloudpath.inventory.domain;

/** Campos editáveis do sistema. Arquitetura nula significa "não informado". */
public record DadosSistema(
        String nome, String descricao, String arquitetura, Ambiente ambiente, Criticidade criticidade) {}
