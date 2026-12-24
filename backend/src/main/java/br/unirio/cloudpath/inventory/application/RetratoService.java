package br.unirio.cloudpath.inventory.application;

import br.unirio.cloudpath.inventory.domain.Dependencia;
import br.unirio.cloudpath.inventory.domain.RetratoSistema;
import br.unirio.cloudpath.inventory.domain.RetratoSistema.DependenciaRetratada;
import br.unirio.cloudpath.inventory.domain.RetratoSistema.TecnologiaRetratada;
import br.unirio.cloudpath.inventory.domain.Sistema;
import br.unirio.cloudpath.inventory.infrastructure.DependenciaRepository;
import br.unirio.cloudpath.inventory.infrastructure.SistemaRepository;
import br.unirio.cloudpath.inventory.infrastructure.TecnologiaRepository;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Retrato do ativo guardado pelas avaliações (RF06, RNF05). Vazio se o sistema não existir ou tiver sido excluído. */
@Service
public class RetratoService {

    // Ordem fixa, para que dois retratos dos mesmos dados sejam iguais.
    private static final Comparator<TecnologiaRetratada> POR_TECNOLOGIA = Comparator.comparing(TecnologiaRetratada::toString);
    private static final Comparator<DependenciaRetratada> POR_VINCULO = Comparator.comparing(DependenciaRetratada::toString);

    private final SistemaRepository sistemas;
    private final TecnologiaRepository tecnologias;
    private final DependenciaRepository dependencias;

    RetratoService(
            SistemaRepository sistemas, TecnologiaRepository tecnologias, DependenciaRepository dependencias) {
        this.sistemas = sistemas;
        this.tecnologias = tecnologias;
        this.dependencias = dependencias;
    }

    @Transactional(readOnly = true)
    public Optional<RetratoSistema> retratar(UUID sistemaId) {
        return sistemas.buscar(sistemaId).map(this::montar);
    }

    /** Impede a exclusão do sistema até o fim da transação. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<RetratoSistema> retratarParaVincular(UUID sistemaId) {
        return sistemas.buscarParaVincular(sistemaId).map(this::montar);
    }

    private RetratoSistema montar(Sistema s) {
        var d = s.getDados();
        var usadas = tecnologias.findBySistemaId(s.getId()).stream()
                .map(t -> t.getDados())
                .map(t -> new TecnologiaRetratada(t.tipo(), t.nome(), t.versaoTecnologia(), t.evidencia()))
                .sorted(POR_TECNOLOGIA)
                .toList();
        return new RetratoSistema(
                d.nome(), d.descricao(), d.arquitetura(), d.ambiente(), d.criticidade(), usadas,
                vinculos(dependencias.findByOrigemId(s.getId()), v -> v.getDados().destino()),
                vinculos(dependencias.findByDestinoIdAndOrigemExcluidoEmIsNull(s.getId()), Dependencia::getOrigem));
    }

    private static List<DependenciaRetratada> vinculos(List<Dependencia> itens, Function<Dependencia, Sistema> outro) {
        return itens.stream()
                .map(v -> {
                    var d = v.getDados();
                    var s = outro.apply(v);
                    return new DependenciaRetratada(
                            s == null ? null : s.getId(), s == null ? d.nomeExterno() : s.getNome(),
                            d.tipo(), d.criticidade(), d.descricao());
                })
                .sorted(POR_VINCULO)
                .toList();
    }
}
