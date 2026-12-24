package br.unirio.cloudpath.inventory.application;

import br.unirio.cloudpath.inventory.application.DependenciaService.Referencia;
import br.unirio.cloudpath.shared.web.ApiException;
import br.unirio.cloudpath.shared.web.CodigoErro;
import java.util.List;
import java.util.Map;

/** Exclusão recusada, com os sistemas que ainda dependem do que seria excluído. */
class SistemaEmUsoException extends ApiException {

    private final transient List<Referencia> dependentes;

    SistemaEmUsoException(List<Referencia> dependentes) {
        super(CodigoErro.SISTEMA_EM_USO);
        this.dependentes = dependentes;
    }

    @Override
    public Map<String, Object> detalhes() {
        return Map.of("dependentes", dependentes);
    }
}
