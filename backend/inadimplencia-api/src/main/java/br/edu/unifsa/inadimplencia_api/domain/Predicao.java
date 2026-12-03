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
        @Index(name = "idx_predicoes_faixa", columnList = "faixa_risco")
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

    @PrePersist
    void aoCriar() {
        this.criadoEm = Instant.now();
    }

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
