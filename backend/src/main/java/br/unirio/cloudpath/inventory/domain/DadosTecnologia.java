package br.unirio.cloudpath.inventory.domain;

/** Versão e evidência nulas significam "não informado". */
public record DadosTecnologia(String tipo, String nome, String versaoTecnologia, String evidencia) {}
