package br.edu.unifsa.inadimplencia_api.domain;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "analises", indexes = @Index(name = "idx_analises_usuario", columnList = "usuario_id"))
public class Analise {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false, updatable = false)
    private Usuario usuario;

    @Column(nullable = false, length = 120)
    private String titulo;

    @Column(name = "dados_json", nullable = false, columnDefinition = "TEXT")
    private String dadosJson;

    @Column(name = "data_referencia", length = 7)
    private String dataReferencia;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    @Column(name = "excluido_em")
    private Instant excluidoEm;

    @Version
    private long versao;

    protected Analise() {
    }

    public Analise(Usuario usuario, String titulo, String dadosJson, String dataReferencia, Instant agora) {
        this.usuario = usuario;
        this.criadoEm = agora;
        atualizar(titulo, dadosJson, dataReferencia, agora);
    }

    public void atualizar(String titulo, String dadosJson, String dataReferencia, Instant agora) {
        this.titulo = titulo;
        this.dadosJson = dadosJson;
        this.dataReferencia = dataReferencia;
        this.atualizadoEm = agora;
    }

    public void excluir(Instant agora) {
        this.excluidoEm = agora;
        this.atualizadoEm = agora;
    }

    public Long getId() { return id; }
    public Usuario getUsuario() { return usuario; }
    public String getTitulo() { return titulo; }
    public String getDadosJson() { return dadosJson; }
    public String getDataReferencia() { return dataReferencia; }
    public Instant getCriadoEm() { return criadoEm; }
    public Instant getAtualizadoEm() { return atualizadoEm; }
}
