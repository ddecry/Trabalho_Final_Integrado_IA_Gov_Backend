package br.edu.unifsa.inadimplencia_api.predicao;

import br.edu.unifsa.inadimplencia_api.analise.AnaliseService;
import br.edu.unifsa.inadimplencia_api.analise.AnaliseService.EntradaPredicao;
import br.edu.unifsa.inadimplencia_api.domain.FaixaRisco;
import br.edu.unifsa.inadimplencia_api.modelo.ModeloClient;
import br.edu.unifsa.inadimplencia_api.modelo.ResultadoModelo;
import br.edu.unifsa.inadimplencia_api.web.ErroApi;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.List;

import static br.edu.unifsa.inadimplencia_api.DadosTeste.dados;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class PredicaoServiceTest {
    private final AnaliseService analises = mock(AnaliseService.class);
    private final ModeloClient modelo = mock(ModeloClient.class);
    private final HistoricoService historico = mock(HistoricoService.class);
    private final PredicaoService service = new PredicaoService(analises, modelo, historico);
    private final EntradaPredicao entrada = new EntradaPredicao(15L, 4L, "2026-12", dados(), List.of("Alerta"));

    @Test
    void executaESalvaCadaResultadoSeparadamente() {
        var resultado = new ResultadoModelo(true, 0.81, FaixaRisco.ALTO, List.of("Fator"), "1.1.0", "Aviso");
        var primeira = mock(PredicaoResponse.class);
        var segunda = mock(PredicaoResponse.class);
        when(analises.entradaParaPredicao("analista", 15L)).thenReturn(entrada);
        when(modelo.prever(entrada.dados())).thenReturn(resultado);
        when(historico.gravar(entrada, resultado)).thenReturn(primeira, segunda);
        assertThat(service.executar("analista", 15L)).isSameAs(primeira);
        assertThat(service.executar("analista", 15L)).isSameAs(segunda);
        verify(modelo, times(2)).prever(entrada.dados());
        verify(historico, times(2)).gravar(entrada, resultado);
    }

    @Test
    void naoGravaQuandoModeloFalha() {
        when(analises.entradaParaPredicao("analista", 15L)).thenReturn(entrada);
        var erro = new ErroApi(HttpStatus.SERVICE_UNAVAILABLE, "Indisponível");
        when(modelo.prever(entrada.dados())).thenThrow(erro);
        assertThatThrownBy(() -> service.executar("analista", 15L)).isSameAs(erro);
        verifyNoInteractions(historico);
    }

    @Test
    void naoChamaModeloSeAnaliseIndisponivel() {
        when(analises.entradaParaPredicao("analista", 15L)).thenThrow(new ErroApi(HttpStatus.NOT_FOUND, "Análise"));
        assertThatThrownBy(() -> service.executar("analista", 15L)).isInstanceOf(ErroApi.class);
        verifyNoInteractions(modelo, historico);
    }
}
