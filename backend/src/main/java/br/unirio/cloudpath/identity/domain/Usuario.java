package br.unirio.cloudpath.identity.domain;

import br.unirio.cloudpath.shared.seguranca.Perfil;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

@Entity
@Table(name = "usuario")
public class Usuario {

    @Id
    private UUID id;

    @Column(nullable = false, updatable = false)
    private UUID organizacaoId;

    @Column(nullable = false)
    private String nome;

    @Column(nullable = false)
    private String email;

    @Column(nullable = false)
    private boolean ativo;

    @Column(nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(nullable = false)
    private Instant atualizadoEm;

    /** Somente leitura: a senha é gravada apenas pelo link de uso único (ADR 0009). */
    @Column(insertable = false, updatable = false)
    private String senhaHash;

    /** Nulo até a primeira gravação, o que distingue registro novo de existente. */
    @Version
    private Long versao;

    @ElementCollection
    @CollectionTable(name = "usuario_perfil", joinColumns = @JoinColumn(name = "usuario_id"))
    @Column(name = "perfil", nullable = false)
    @Enumerated(EnumType.STRING)
    private Set<Perfil> perfis = new TreeSet<>();

    protected Usuario() {}

    public Usuario(UUID organizacaoId, String nome, String email, Set<Perfil> perfis, Instant agora) {
        this.id = UUID.randomUUID();
        this.organizacaoId = organizacaoId;
        this.nome = nome;
        this.email = email;
        this.perfis.addAll(perfis);
        this.ativo = true;
        this.criadoEm = agora;
        this.atualizadoEm = agora;
    }

    public void renomear(String nome, Instant agora) {
        this.nome = nome;
        this.atualizadoEm = agora;
    }

    public void mudarEmail(String email, Instant agora) {
        this.email = email;
        this.atualizadoEm = agora;
    }

    public void definirPerfis(Set<Perfil> perfis, Instant agora) {
        this.perfis.retainAll(perfis);
        this.perfis.addAll(perfis);
        this.atualizadoEm = agora;
    }

    public void definirAtivo(boolean ativo, Instant agora) {
        this.ativo = ativo;
        this.atualizadoEm = agora;
    }

    /** Capaz de entrar e administrar a organização. */
    public boolean administradorApto() {
        return ativo && temSenha() && perfis.contains(Perfil.ADMINISTRADOR);
    }

    public boolean temSenha() {
        return senhaHash != null;
    }

    public UUID getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getEmail() {
        return email;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public Long getVersao() {
        return versao;
    }

    public Set<Perfil> getPerfis() {
        return Set.copyOf(perfis);
    }
}
