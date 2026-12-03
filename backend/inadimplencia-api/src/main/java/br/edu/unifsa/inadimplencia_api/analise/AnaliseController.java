package br.edu.unifsa.inadimplencia_api.analise;

import br.edu.unifsa.inadimplencia_api.web.Pagina;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.security.Principal;

@RestController
@RequestMapping("/analises")
@Tag(name = "Análises")
@SecurityRequirement(name = "bearerAuth")
@ApiResponse(responseCode = "401", description = "Autenticação necessária", content = @Content)
public class AnaliseController {

    private final AnaliseService analises;

    public AnaliseController(AnaliseService analises) {
        this.analises = analises;
    }

    @PostMapping
    @Operation(summary = "Cadastra uma análise com os dados de um cliente")
    @ApiResponse(responseCode = "201", description = "Análise criada")
    @ApiResponse(responseCode = "422", description = "Dados inválidos")
    public ResponseEntity<AnaliseResponse> criar(
            Principal usuario,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
                    schema = @Schema(implementation = AnaliseRequest.class),
                    examples = @ExampleObject(value = AnaliseRequest.EXEMPLO)))
            @Valid @RequestBody AnaliseRequest pedido) {
        var criada = analises.criar(usuario.getName(), pedido);
        return ResponseEntity.created(URI.create("/analises/" + criada.id())).body(criada);
    }

    @GetMapping
    @Operation(summary = "Lista as análises ativas visíveis ao perfil autenticado")
    public Pagina<AnaliseResponse> listar(Principal usuario,
                                        @RequestParam(defaultValue = "0") int pagina,
                                        @RequestParam(defaultValue = "20") int tamanho) {
        return analises.listar(usuario.getName(), pagina, tamanho);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulta uma análise ativa")
    @ApiResponse(responseCode = "404", description = "Análise indisponível")
    public AnaliseResponse consultar(Principal usuario, @PathVariable Long id) {
        return analises.consultar(usuario.getName(), id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Substitui os dados de uma análise do usuário autenticado")
    @ApiResponse(responseCode = "404", description = "Análise indisponível")
    @ApiResponse(responseCode = "422", description = "Dados inválidos")
    public AnaliseResponse atualizar(
            Principal usuario, @PathVariable Long id,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
                    schema = @Schema(implementation = AnaliseRequest.class),
                    examples = @ExampleObject(value = AnaliseRequest.EXEMPLO)))
            @Valid @RequestBody AnaliseRequest pedido) {
        return analises.atualizar(usuario.getName(), id, pedido);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Arquiva uma análise do usuário preservando suas predições")
    @ApiResponse(responseCode = "204", description = "Análise arquivada")
    @ApiResponse(responseCode = "404", description = "Análise indisponível")
    public ResponseEntity<Void> excluir(Principal usuario, @PathVariable Long id) {
        analises.excluir(usuario.getName(), id);
        return ResponseEntity.noContent().build();
    }
}
