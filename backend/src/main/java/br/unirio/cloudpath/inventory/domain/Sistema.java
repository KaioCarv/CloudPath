package br.unirio.cloudpath.inventory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Formula;

/** Ativo do inventário (RF02). A exclusão é lógica, para preservar o histórico. */
@Entity
@Table(name = "sistema")
public class Sistema {

    @Id
    private UUID id;

    @Column(nullable = false, updatable = false)
    private UUID organizacaoId;

    @Column(nullable = false)
    private String nome;

    /** Calculado pelo banco, sem maiúsculas nem acentos. Serve à busca e à ordenação. */
    @Column(insertable = false, updatable = false)
    private String nomeBusca;

    @Column(nullable = false)
    private String descricao;

    private String arquitetura;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private Ambiente ambiente;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private Criticidade criticidade;

    @Formula("(select v.situacao from sistema_situacao v where v.sistema_id = id)")
    @Enumerated(EnumType.STRING)
    private SituacaoAvaliacao situacao;

    @Column(nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(nullable = false)
    private Instant atualizadoEm;

    @Column(insertable = false)
    private Instant excluidoEm;

    @Version
    private Long versao;

    protected Sistema() {}

    public Sistema(UUID organizacaoId, DadosSistema dados, Instant agora) {
        this.id = UUID.randomUUID();
        this.organizacaoId = organizacaoId;
        this.situacao = SituacaoAvaliacao.SEM_AVALIACAO;
        this.criadoEm = agora;
        aplicar(dados, agora);
    }

    public void alterar(DadosSistema dados, Instant agora) {
        aplicar(dados, agora);
    }

    public void excluir(Instant agora) {
        this.excluidoEm = agora;
        this.atualizadoEm = agora;
    }

    public DadosSistema getDados() {
        return new DadosSistema(nome, descricao, arquitetura, ambiente, criticidade);
    }

    public UUID getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public SituacaoAvaliacao getSituacao() {
        return situacao;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public Instant getAtualizadoEm() {
        return atualizadoEm;
    }

    public Long getVersao() {
        return versao;
    }

    private void aplicar(DadosSistema dados, Instant agora) {
        this.nome = dados.nome();
        this.descricao = dados.descricao();
        this.arquitetura = dados.arquitetura();
        this.ambiente = dados.ambiente();
        this.criticidade = dados.criticidade();
        this.atualizadoEm = agora;
    }
}
