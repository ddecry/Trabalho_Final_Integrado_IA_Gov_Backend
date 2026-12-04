package br.edu.unifsa.inadimplencia_api.revisao;

import br.edu.unifsa.inadimplencia_api.domain.ResultadoRevisao;
import br.edu.unifsa.inadimplencia_api.domain.StatusRevisao;
import br.edu.unifsa.inadimplencia_api.web.Pagina;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.security.Principal;

@RestController
@Tag(name = "Revisão humana")
@SecurityRequirement(name = "bearerAuth")
@ApiResponse(responseCode = "401", description = "Autenticação necessária")
public class RevisaoController {
    private final RevisaoService revisoes;

    public RevisaoController(RevisaoService revisoes) {
        this.revisoes = revisoes;
    }

    @PostMapping("/predicoes/{id}/revisao")
    @Operation(summary = "Solicita a revisão humana de uma predição própria")
    @ApiResponse(responseCode = "201", description = "Revisão solicitada")
    @ApiResponse(responseCode = "404", description = "Predição indisponível")
    @ApiResponse(responseCode = "409", description = "Já existe revisão para esta predição")
    public ResponseEntity<RevisaoResponse> solicitar(Principal usuario, @PathVariable Long id,
                                                     @Valid @RequestBody Solicitacao pedido) {
        var revisao = revisoes.solicitar(usuario.getName(), id, pedido.motivo());
        return ResponseEntity.created(URI.create("/predicoes/" + id + "/revisao")).body(revisao);
    }

    @GetMapping("/predicoes/{id}/revisao")
    @Operation(summary = "Consulta a revisão de uma predição visível ao usuário")
    @ApiResponse(responseCode = "404", description = "Predição ou revisão indisponível")
    public RevisaoResponse consultar(Principal usuario, @PathVariable Long id) {
        return revisoes.consultar(usuario.getName(), id);
    }

    @GetMapping("/gestor/revisoes")
    @Operation(summary = "Lista as revisões para o gestor")
    @ApiResponse(responseCode = "403", description = "Acesso reservado ao gestor")
    public Pagina<RevisaoResponse> listar(Principal usuario,
                                        @RequestParam(required = false) StatusRevisao status,
                                        @RequestParam(defaultValue = "0") int pagina,
                                        @RequestParam(defaultValue = "20") int tamanho) {
        return revisoes.listar(usuario.getName(), status, pagina, tamanho);
    }

    @PutMapping("/gestor/revisoes/{id}")
    @Operation(summary = "Registra o parecer e conclui a revisão humana")
    @ApiResponse(responseCode = "403", description = "O gestor não pode revisar sua própria predição")
    @ApiResponse(responseCode = "409", description = "Revisão já concluída")
    public RevisaoResponse resolver(Principal usuario, @PathVariable Long id,
                                    @Valid @RequestBody Resolucao pedido) {
        return revisoes.resolver(usuario.getName(), id, pedido.resultado(), pedido.justificativa());
    }

    public record Solicitacao(
            @NotBlank @Size(max = 2000)
            @Schema(example = "Os dados foram conferidos e o caso precisa de uma segunda avaliação.")
            String motivo) {}

    public record Resolucao(
            @NotNull @Schema(example = "MANTIDA") ResultadoRevisao resultado,
            @NotBlank @Size(max = 2000)
            @Schema(example = "O parecer considerou os pagamentos e os fatores registrados.")
            String justificativa) {}
}
