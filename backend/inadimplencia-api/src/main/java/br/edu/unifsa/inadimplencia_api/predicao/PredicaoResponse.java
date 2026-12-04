package br.edu.unifsa.inadimplencia_api.predicao;

import br.edu.unifsa.inadimplencia_api.domain.FaixaRisco;
import br.edu.unifsa.inadimplencia_api.revisao.RevisaoResponse;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.List;

public record PredicaoResponse(Long id, Long analiseId, Long usuarioId, Instant criadoEm, String dataReferencia,
                               JsonNode entrada, boolean inadimplentePrevisto, double probabilidade,
                               FaixaRisco faixaRisco, List<String> principaisFatores, String versaoModelo,
                               String aviso, List<String> alertas, RevisaoResponse revisao) {
}
