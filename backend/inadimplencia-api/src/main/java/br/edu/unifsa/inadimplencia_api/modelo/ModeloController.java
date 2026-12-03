package br.edu.unifsa.inadimplencia_api.modelo;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

@RestController
@RequestMapping("/modelo")
@Tag(name = "Modelo")
@SecurityRequirement(name = "bearerAuth")
public class ModeloController {
    private final ModeloClient modelo;

    public ModeloController(ModeloClient modelo) {
        this.modelo = modelo;
    }

    @GetMapping("/metadados")
    @Operation(summary = "Consulta a versão, as métricas e o schema do modelo em uso")
    @ApiResponse(responseCode = "200", description = "Metadados e schema do modelo")
    @ApiResponse(responseCode = "503", description = "Serviço de predição indisponível")
    public JsonNode metadados() {
        return modelo.metadados();
    }
}
