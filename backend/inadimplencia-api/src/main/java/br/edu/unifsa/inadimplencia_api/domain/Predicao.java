package br.edu.unifsa.inadimplencia_api.domain;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Registro de auditoria de cada predicao feita.
 * LGPD: SEX e ID nunca entram aqui. A entrada guardada e exatamente
 * o JSON que foi enviado ao modelo (que ja nao aceita esses campos).
 */
@Entity
@Table(name = "predicoes", indexes = {
        @Index(name = "idx_predicoes_criado_em", columnList = "criado_em"),
        @Index(name = "idx_predicoes_usuario", columnList = "usuario_id"),
        @Index(name = "idx_predicoes_faixa", columnList = "faixa_risco"),
        @Index(name = "idx_predicoes_analise", columnList = "analise_id")
})
public class Predicao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    // JSON da entrada e dos fatores guardado como texto (simples e portavel).
    @Column(name = "entrada_json", nullable = false, columnDefinition = "TEXT")
    private String entradaJson;

    @Column(name = "inadimplente_previsto", nullable = false)
    private boolean inadimplentePrevisto;

    @Column(nullable = false)
    private double probabilidade;

    @Enumerated(EnumType.STRING)
    @Column(name = "faixa_risco", nullable = false, length = 10)
    private FaixaRisco faixaRisco;

    @Column(name = "fatores_json", columnDefinition = "TEXT")
    private String fatoresJson;

    @Column(name = "versao_modelo", nullable = false, length = 20)
    private String versaoModelo;

    // Registros anteriores à introdução do CRUD não possuem análise associada.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "analise_id", updatable = false)
    private Analise analise;

    @Column(name = "data_referencia", length = 7, updatable = false)
    private String dataReferencia;

    @Column(name = "alertas_json", columnDefinition = "TEXT", updatable = false)
    private String alertasJson;

    @Column(columnDefinition = "TEXT", updatable = false)
    private String aviso;

    public Predicao() {
    }

    public Predicao(Analise analise, Usuario usuario, String entradaJson, String dataReferencia,
                    boolean inadimplentePrevisto, double probabilidade, FaixaRisco faixaRisco,
                    String fatoresJson, String versaoModelo, String aviso, String alertasJson) {
        this.analise = java.util.Objects.requireNonNull(analise);
        this.usuario = usuario;
        this.entradaJson = entradaJson;
        this.dataReferencia = dataReferencia;
        this.inadimplentePrevisto = inadimplentePrevisto;
        this.probabilidade = probabilidade;
        this.faixaRisco = faixaRisco;
        this.fatoresJson = fatoresJson;
        this.versaoModelo = versaoModelo;
        this.aviso = aviso;
        this.alertasJson = alertasJson;
    }

    @PrePersist
    void aoCriar() {
        this.criadoEm = Instant.now();
    }

    public Analise getAnalise() { return analise; }
    public String getDataReferencia() { return dataReferencia; }
    public String getAlertasJson() { return alertasJson; }
    public String getAviso() { return aviso; }

    public Long getId() { return id; }
    public Usuario getUsuario() { return usuario; }
    public void setUsuario(Usuario usuario) { this.usuario = usuario; }
    public Instant getCriadoEm() { return criadoEm; }
    public String getEntradaJson() { return entradaJson; }
    public void setEntradaJson(String entradaJson) { this.entradaJson = entradaJson; }
    public boolean isInadimplentePrevisto() { return inadimplentePrevisto; }
    public void setInadimplentePrevisto(boolean v) { this.inadimplentePrevisto = v; }
    public double getProbabilidade() { return probabilidade; }
    public void setProbabilidade(double probabilidade) { this.probabilidade = probabilidade; }
    public FaixaRisco getFaixaRisco() { return faixaRisco; }
    public void setFaixaRisco(FaixaRisco faixaRisco) { this.faixaRisco = faixaRisco; }
    public String getFatoresJson() { return fatoresJson; }
    public void setFatoresJson(String fatoresJson) { this.fatoresJson = fatoresJson; }
    public String getVersaoModelo() { return versaoModelo; }
    public void setVersaoModelo(String versaoModelo) { this.versaoModelo = versaoModelo; }
}
