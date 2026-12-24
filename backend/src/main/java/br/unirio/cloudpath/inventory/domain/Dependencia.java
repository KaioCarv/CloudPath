package br.unirio.cloudpath.inventory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

/** O sistema de origem depende do destino (RF04). A FK composta garante a mesma organização (RN09). */
@Entity
@Table(name = "dependencia")
public class Dependencia {

    @Id
    private UUID id;

    @Column(nullable = false, updatable = false)
    private UUID organizacaoId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "origem_id", updatable = false)
    private Sistema origem;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "destino_id")
    private Sistema destino;

    private String nomeExterno;

    @Column(nullable = false)
    private String tipo;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private Criticidade criticidade;

    @Column(nullable = false)
    private String descricao;

    @Column(nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(nullable = false)
    private Instant atualizadoEm;

    @Version
    private Long versao;

    protected Dependencia() {}

    public Dependencia(UUID organizacaoId, Sistema origem, DadosDependencia dados, Instant agora) {
        this.id = UUID.randomUUID();
        this.organizacaoId = organizacaoId;
        this.origem = origem;
        this.criadoEm = agora;
        aplicar(dados, agora);
    }

    public void alterar(DadosDependencia dados, Instant agora) {
        aplicar(dados, agora);
    }

    public DadosDependencia getDados() {
        return new DadosDependencia(destino, nomeExterno, tipo, criticidade, descricao);
    }

    public UUID getId() {
        return id;
    }

    public Sistema getOrigem() {
        return origem;
    }

    public Long getVersao() {
        return versao;
    }

    private void aplicar(DadosDependencia dados, Instant agora) {
        this.destino = dados.destino();
        this.nomeExterno = dados.nomeExterno();
        this.tipo = dados.tipo();
        this.criticidade = dados.criticidade();
        this.descricao = dados.descricao();
        this.atualizadoEm = agora;
    }
}
