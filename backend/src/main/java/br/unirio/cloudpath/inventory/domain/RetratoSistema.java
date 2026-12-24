package br.unirio.cloudpath.inventory.domain;

import java.util.List;
import java.util.UUID;

/** Cópia dos dados de um sistema em um instante, independente das alterações seguintes. */
public record RetratoSistema(
        String nome, String descricao, String arquitetura, Ambiente ambiente, Criticidade criticidade,
        List<TecnologiaRetratada> tecnologias, List<DependenciaRetratada> dependencias,
        List<DependenciaRetratada> dependentes) {

    public record TecnologiaRetratada(String tipo, String nome, String versaoTecnologia, String evidencia) {}

    /**
     * O outro lado do vínculo: de quem o sistema depende ou quem depende dele.
     *
     * @param sistemaId nulo quando a dependência é externa
     */
    public record DependenciaRetratada(
            UUID sistemaId, String nome, String tipo, Criticidade criticidade, String descricao) {}

    public RetratoSistema {
        tecnologias = List.copyOf(tecnologias);
        dependencias = List.copyOf(dependencias);
        dependentes = List.copyOf(dependentes);
    }
}
