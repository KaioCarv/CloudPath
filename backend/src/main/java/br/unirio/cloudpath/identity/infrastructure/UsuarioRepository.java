package br.unirio.cloudpath.identity.infrastructure;

import br.unirio.cloudpath.identity.domain.Usuario;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UsuarioRepository extends JpaRepository<Usuario, UUID> {}
