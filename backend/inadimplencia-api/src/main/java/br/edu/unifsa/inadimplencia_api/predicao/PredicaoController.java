package br.edu.unifsa.inadimplencia_api.predicao;

import br.edu.unifsa.inadimplencia_api.domain.FaixaRisco;
import br.edu.unifsa.inadimplencia_api.web.Pagina;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.security.Principal;
import java.time.Instant;

@RestController
@Tag(name = "Predições e histórico")
@SecurityRequirement(name = "bearerAuth")
@ApiResponse(responseCode = "401", description = "Autenticação necessária")
public class PredicaoController {
    private final PredicaoService predicoes;
    private final HistoricoService historico;

    public PredicaoController(PredicaoService predicoes, HistoricoService historico) {
        this.predicoes = predicoes;
        this.historico = historico;
    }

    @PostMapping("/analises/{id}/predicoes")
    @Operation(summary = "Executa o modelo sobre a análise e grava uma nova predição")
    @ApiResponse(responseCode = "201", description = "Predição registrada")
    @ApiResponse(responseCode = "404", description = "Análise indisponível")
    @ApiResponse(responseCode = "422", description = "Dados da análise rejeitados")
    @ApiResponse(responseCode = "502", description = "Resposta inválida do modelo")
    @ApiResponse(responseCode = "503", description = "Modelo indisponível")
    @ApiResponse(responseCode = "504", description = "Tempo de resposta do modelo excedido")
    public ResponseEntity<PredicaoResponse> executar(Principal usuario, @PathVariable Long id) {
        var resultado = predicoes.executar(usuario.getName(), id);
        return ResponseEntity.created(URI.create("/predicoes/" + resultado.id())).body(resultado);
    }

    @GetMapping("/predicoes")
    @Operation(summary = "Lista o histórico visível ao usuário, com filtros e paginação")
    public Pagina<PredicaoResponse> listar(
            Principal usuario,
            @Parameter(description = "Início inclusivo em ISO-8601 UTC", example = "2026-12-01T00:00:00Z")
            @RequestParam(required = false) Instant inicio,
            @Parameter(description = "Fim exclusivo em ISO-8601 UTC", example = "2027-01-01T00:00:00Z")
            @RequestParam(required = false) Instant fim,
            @Parameter(description = "Gestores podem filtrar por qualquer ID de usuário")
            @RequestParam(required = false) Long usuarioId,
            @RequestParam(required = false) FaixaRisco faixaRisco,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamanho) {
        return historico.listar(usuario.getName(), null, new FiltroPredicoes(inicio, fim, usuarioId, faixaRisco), pagina, tamanho);
    }

    @GetMapping("/analises/{id}/predicoes")
    @Operation(summary = "Lista as execuções anteriores da análise, inclusive se arquivada")
    public Pagina<PredicaoResponse> listarDaAnalise(Principal usuario, @PathVariable Long id,
                                                   @RequestParam(defaultValue = "0") int pagina,
                                                   @RequestParam(defaultValue = "20") int tamanho) {
        return historico.listar(usuario.getName(), id, new FiltroPredicoes(null, null, null, null), pagina, tamanho);
    }

    @GetMapping("/predicoes/{id}")
    @Operation(summary = "Consulta uma execução e seu pedido de revisão, quando houver")
    @ApiResponse(responseCode = "404", description = "Predição indisponível")
    public PredicaoResponse consultar(Principal usuario, @PathVariable Long id) {
        return historico.consultar(usuario.getName(), id);
    }
}
