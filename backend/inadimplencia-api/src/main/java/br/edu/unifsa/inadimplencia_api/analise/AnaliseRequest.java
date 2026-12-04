package br.edu.unifsa.inadimplencia_api.analise;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.JsonNode;

import java.util.Map;

public record AnaliseRequest(
        @NotBlank @Size(max = 120)
        @Schema(description = "Referência interna. Use um título que não identifique o cliente.", example = "Caso de demonstração")
        String titulo,

        @Schema(description = "Mês opcional da referência dos dados, no formato AAAA-MM.", example = "2026-11")
        String dataReferencia,

        @NotNull
        @Schema(description = "Campos de entrada do modelo conforme GET /modelo/metadados. Use os nomes e tipos publicados.")
        Map<String, JsonNode> dados) {

    public static final String EXEMPLO = """
            {
              "titulo": "Caso de demonstração",
              "dados": {
                "LIMIT_BAL": 50000, "EDUCATION": 2, "MARRIAGE": 1, "AGE": 34,
                "PAY_0": -1, "PAY_2": -1, "PAY_3": -1, "PAY_4": -1, "PAY_5": -1, "PAY_6": -1,
                "BILL_AMT1": 4000, "BILL_AMT2": 3500, "BILL_AMT3": 3000,
                "BILL_AMT4": 2500, "BILL_AMT5": 2000, "BILL_AMT6": 1500,
                "PAY_AMT1": 4000, "PAY_AMT2": 3500, "PAY_AMT3": 3000,
                "PAY_AMT4": 2500, "PAY_AMT5": 2000, "PAY_AMT6": 1500
              }
            }
            """;
}
