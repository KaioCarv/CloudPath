package br.unirio.cloudpath.shared.seguranca;

import java.util.Set;
import java.util.UUID;

/** Identidade derivada da sessão. É a única origem da organização em uma requisição. */
public record UsuarioAutenticado(
        UUID id, String nome, String email, UUID organizacaoId, String organizacaoNome, Set<Perfil> perfis) {

    public UsuarioAutenticado {
        perfis = Set.copyOf(perfis);
    }

    @Override
    public String toString() {
        return "UsuarioAutenticado[id=" + id + "]";
    }
}
