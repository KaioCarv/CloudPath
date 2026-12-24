package br.unirio.cloudpath.decisionmodel.domain;

/** Aresta do grafo, entre códigos de nós do mesmo modelo. */
public record Transicao(String origem, Resposta resposta, String destino) {}
