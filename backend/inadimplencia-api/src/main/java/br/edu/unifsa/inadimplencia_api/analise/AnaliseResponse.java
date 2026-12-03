package br.edu.unifsa.inadimplencia_api.analise;

import java.time.Instant;
import java.util.List;
import tools.jackson.databind.JsonNode;

public record AnaliseResponse(Long id, Long usuarioId, String titulo, String dataReferencia,
                              JsonNode dados, List<String> alertas, Instant criadoEm, Instant atualizadoEm) {
}
