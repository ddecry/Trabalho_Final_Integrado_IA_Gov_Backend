package br.edu.unifsa.inadimplencia_api.revisao;

import br.edu.unifsa.inadimplencia_api.domain.ResultadoRevisao;
import br.edu.unifsa.inadimplencia_api.domain.RevisaoHumana;
import br.edu.unifsa.inadimplencia_api.domain.StatusRevisao;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

public record RevisaoResponse(Long id, Long predicaoId, Long solicitanteId, String motivo,
                              StatusRevisao status, ResultadoRevisao resultado, Long revisorId,
                              String justificativa, Instant criadoEm, Instant prazoResolucao, Instant resolvidoEm) {
    public static RevisaoResponse de(RevisaoHumana revisao) {
        var revisor = revisao.getResolvidoPor();
        return new RevisaoResponse(revisao.getId(), revisao.getPredicao().getId(),
                revisao.getSolicitadoPor().getId(), revisao.getMotivo(), revisao.getStatus(),
                revisao.getResultado(), revisor == null ? null : revisor.getId(),
                revisao.getParecerGestor(), revisao.getCriadoEm(),
                revisao.getCriadoEm().plus(15, ChronoUnit.DAYS), revisao.getResolvidoEm());
    }
}
