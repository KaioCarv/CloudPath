package br.unirio.cloudpath.inventory.infrastructure;

import br.unirio.cloudpath.inventory.domain.Dependencia;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/** Origem excluída não conta como dependente. */
public interface DependenciaRepository extends JpaRepository<Dependencia, UUID> {

    @EntityGraph(attributePaths = {"origem", "destino"})
    Page<Dependencia> findByOrigemId(UUID origemId, Pageable pagina);

    @EntityGraph(attributePaths = {"origem", "destino"})
    Page<Dependencia> findByDestinoIdAndOrigemExcluidoEmIsNull(UUID destinoId, Pageable pagina);

    @EntityGraph(attributePaths = {"origem", "destino"})
    List<Dependencia> findByOrigemId(UUID origemId);

    @EntityGraph(attributePaths = {"origem", "destino"})
    List<Dependencia> findByDestinoIdAndOrigemExcluidoEmIsNull(UUID destinoId);

    Optional<Dependencia> findByIdAndOrigemId(UUID id, UUID origemId);
}
