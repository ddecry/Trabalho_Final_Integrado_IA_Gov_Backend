package br.edu.unifsa.inadimplencia_api.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "revisoes_humanas")
public class RevisaoHumana {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "predicao_id", nullable = false)
    private Predicao predicao;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "solicitado_por_id", nullable = false)
    private Usuario solicitadoPor;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String motivo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusRevisao status = StatusRevisao.PENDENTE;

    @Column(name = "parecer_gestor", columnDefinition = "TEXT")
    private String parecerGestor;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(name = "resolvido_em")
    private Instant resolvidoEm;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resolvido_por_id")
    private Usuario resolvidoPor;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private ResultadoRevisao resultado;

    @PrePersist
    void aoCriar() {
        this.criadoEm = Instant.now();
    }

    public void resolver(Usuario gestor, ResultadoRevisao resultado, String justificativa, Instant agora) {
        this.resolvidoPor = gestor;
        this.resultado = resultado;
        this.parecerGestor = justificativa;
        this.resolvidoEm = agora;
        this.status = StatusRevisao.CONCLUIDA;
    }

    public Usuario getResolvidoPor() { return resolvidoPor; }
    public ResultadoRevisao getResultado() { return resultado; }
    public Long getId() { return id; }
    public Predicao getPredicao() { return predicao; }
    public void setPredicao(Predicao predicao) { this.predicao = predicao; }
    public Usuario getSolicitadoPor() { return solicitadoPor; }
    public void setSolicitadoPor(Usuario solicitadoPor) { this.solicitadoPor = solicitadoPor; }
    public String getMotivo() { return motivo; }
    public void setMotivo(String motivo) { this.motivo = motivo; }
    public StatusRevisao getStatus() { return status; }
    public void setStatus(StatusRevisao status) { this.status = status; }
    public String getParecerGestor() { return parecerGestor; }
    public void setParecerGestor(String parecerGestor) { this.parecerGestor = parecerGestor; }
    public Instant getCriadoEm() { return criadoEm; }
    public Instant getResolvidoEm() { return resolvidoEm; }
    public void setResolvidoEm(Instant resolvidoEm) { this.resolvidoEm = resolvidoEm; }
}
