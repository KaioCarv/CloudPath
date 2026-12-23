package br.unirio.cloudpath.identity.infrastructure;

import br.unirio.cloudpath.identity.domain.Usuario;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UsuarioRepository extends JpaRepository<Usuario, UUID> {

    /** Administradores da organização vigente que conseguem entrar. */
    @Query("""
            select count(u) from Usuario u join u.perfis p
             where u.ativo = true and u.senhaHash is not null
               and p = br.unirio.cloudpath.shared.seguranca.Perfil.ADMINISTRADOR
            """)
    long contarAdministradoresAptos();
}
