package br.unirio.cloudpath.inventory.infrastructure;

import br.unirio.cloudpath.inventory.domain.Tecnologia;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TecnologiaRepository extends JpaRepository<Tecnologia, UUID> {

    Page<Tecnologia> findBySistemaId(UUID sistemaId, Pageable pagina);

    Optional<Tecnologia> findByIdAndSistemaId(UUID id, UUID sistemaId);
}
