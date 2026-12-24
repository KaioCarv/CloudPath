package br.unirio.cloudpath.decisionmodel.application;

import br.unirio.cloudpath.decisionmodel.domain.Modelo;
import br.unirio.cloudpath.decisionmodel.domain.MotorDecisao;
import br.unirio.cloudpath.decisionmodel.domain.Resposta;
import br.unirio.cloudpath.decisionmodel.domain.Resultado;
import br.unirio.cloudpath.decisionmodel.infrastructure.ModeloRepository;
import br.unirio.cloudpath.shared.web.RecursoNaoEncontradoException;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Execução de um modelo gravado (RF09). É por aqui que as avaliações usam o motor. */
@Service
public class MotorDecisaoService {

    private final ModeloRepository modelos;

    MotorDecisaoService(ModeloRepository modelos) {
        this.modelos = modelos;
    }

    /** Só versão publicada e visível à organização é executada (RN01). Rascunho equivale a inexistente. */
    @Transactional(readOnly = true)
    public Resultado executar(UUID modeloId, Map<String, Resposta> respostas) {
        modelos.buscar(modeloId).filter(Modelo::publicado).orElseThrow(RecursoNaoEncontradoException::new);
        return new MotorDecisao(modelos.carregarGrafo(modeloId)).executar(respostas);
    }
}
