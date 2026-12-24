package br.unirio.cloudpath.inventory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

/** Tecnologia usada por um sistema (RF03). */
@Entity
@Table(name = "tecnologia_sistema")
public class Tecnologia {

    @Id
    private UUID id;

    @Column(nullable = false, updatable = false)
    private UUID organizacaoId;

    @Column(nullable = false, updatable = false)
    private UUID sistemaId;

    @Column(nullable = false)
    private String tipo;

    @Column(nullable = false)
    private String nome;

    private String versaoTecnologia;

    private String evidencia;

    @Column(nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(nullable = false)
    private Instant atualizadoEm;

    /** Controle de concorrência, sem relação com a versão da tecnologia. */
    @Version
    private Long versao;

    protected Tecnologia() {}

    public Tecnologia(UUID organizacaoId, UUID sistemaId, DadosTecnologia dados, Instant agora) {
        this.id = UUID.randomUUID();
        this.organizacaoId = organizacaoId;
        this.sistemaId = sistemaId;
        this.criadoEm = agora;
        aplicar(dados, agora);
    }

    public void alterar(DadosTecnologia dados, Instant agora) {
        aplicar(dados, agora);
    }

    public DadosTecnologia getDados() {
        return new DadosTecnologia(tipo, nome, versaoTecnologia, evidencia);
    }

    public UUID getId() {
        return id;
    }

    public Long getVersao() {
        return versao;
    }

    private void aplicar(DadosTecnologia dados, Instant agora) {
        this.tipo = dados.tipo();
        this.nome = dados.nome();
        this.versaoTecnologia = dados.versaoTecnologia();
        this.evidencia = dados.evidencia();
        this.atualizadoEm = agora;
    }
}
