package br.unirio.cloudpath.decisionmodel.application;

import br.unirio.cloudpath.decisionmodel.domain.Modelo;
import br.unirio.cloudpath.decisionmodel.domain.ModeloExecutavel;
import br.unirio.cloudpath.decisionmodel.domain.MotorDecisao;
import br.unirio.cloudpath.decisionmodel.domain.No.Criterio;
import br.unirio.cloudpath.decisionmodel.infrastructure.ModeloRepository;
import br.unirio.cloudpath.shared.web.RecursoNaoEncontradoException;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Acesso ao motor para um modelo gravado (RF09). É por aqui que as avaliações o executam. */
@Service
public class MotorDecisaoService {

    private final ModeloRepository modelos;

    MotorDecisaoService(ModeloRepository modelos) {
        this.modelos = modelos;
    }

    /** Só versão publicada e visível à organização é executada (RN01). Rascunho equivale a inexistente. */
    @Transactional(readOnly = true)
    public ModeloExecutavel carregar(UUID modeloId) {
        var modelo = modelos.buscar(modeloId).filter(Modelo::publicado)
                .orElseThrow(RecursoNaoEncontradoException::new);
        var grafo = modelos.carregarGrafo(modeloId);
        var criterios = grafo.nos().stream()
                .filter(Criterio.class::isInstance).map(Criterio.class::cast)
                .collect(Collectors.toMap(Criterio::codigo, c -> c));
        return new ModeloExecutavel(modeloId, modelo.identificador(), new MotorDecisao(grafo), criterios);
    }
}
