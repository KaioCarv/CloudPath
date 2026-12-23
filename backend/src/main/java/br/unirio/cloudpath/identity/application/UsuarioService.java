package br.unirio.cloudpath.identity.application;

import br.unirio.cloudpath.identity.domain.Usuario;
import br.unirio.cloudpath.identity.infrastructure.UsuarioRepository;
import br.unirio.cloudpath.shared.seguranca.Perfil;
import br.unirio.cloudpath.shared.web.RecursoNaoEncontradoException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Consulta de usuários da organização (RF23). O escopo é aplicado pelo banco (ADR 0003). */
@Service
public class UsuarioService {

    public record UsuarioResumo(
            UUID id, String nome, String email, List<Perfil> perfis, boolean ativo, Instant criadoEm, long versao) {}

    private final UsuarioRepository usuarios;

    UsuarioService(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    @Transactional(readOnly = true)
    public Page<UsuarioResumo> listar(int pagina, int tamanho) {
        return usuarios.findAll(PageRequest.of(pagina, tamanho, Sort.by("nome", "id")))
                .map(UsuarioService::resumir);
    }

    @Transactional(readOnly = true)
    public UsuarioResumo buscar(UUID id) {
        return usuarios.findById(id).map(UsuarioService::resumir).orElseThrow(RecursoNaoEncontradoException::new);
    }

    private static UsuarioResumo resumir(Usuario u) {
        return new UsuarioResumo(
                u.getId(), u.getNome(), u.getEmail(), u.getPerfis().stream().sorted().toList(), u.isAtivo(),
                u.getCriadoEm(), u.getVersao());
    }
}
