package br.edu.unifsa.inadimplencia_api.modelo;

import br.edu.unifsa.inadimplencia_api.domain.FaixaRisco;
import br.edu.unifsa.inadimplencia_api.web.ErroApi;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;

import java.time.Duration;
import java.util.List;

import static br.edu.unifsa.inadimplencia_api.DadosTeste.dados;
import static br.edu.unifsa.inadimplencia_api.modelo.ModeloHttpStub.PREDICAO;
import static org.assertj.core.api.Assertions.*;

class ModeloClientTest {
    private final ModeloHttpStub stub = new ModeloHttpStub();
    private final ModeloClient client = new ModeloClient(stub.url(), Duration.ofSeconds(3));

    @AfterEach
    void encerrar() {
        stub.close();
    }

    @Test
    void enviaJsonNoContratoEMapeiaResultado() {
        assertThat(client.prever(dados())).isEqualTo(new ResultadoModelo(true, 0.78, FaixaRisco.ALTO,
                List.of("Atraso recente"), "1.1.0", "Apenas apoio à decisão."));
        var chamada = stub.ultimaPredicao();
        assertThat(chamada.metodo()).isEqualTo("POST");
        assertThat(chamada.tipo()).startsWith("application/json");
        assertThat(chamada.dados()).isEqualTo(dados());
    }

    @Test
    void consultaEValidaMetadados() {
        assertThat(client.metadados().at("/metadata/versao_modelo").asString()).isEqualTo("1.1.0");
        stub.metadados(200, "{\"metadata\":{\"versao_modelo\":\"1.1.0\"}}");
        comStatus(HttpStatus.BAD_GATEWAY, client::metadados);
        stub.metadados(200, "{}");
        comStatus(HttpStatus.BAD_GATEWAY, client::metadados);
        stub.metadados(204, "");
        comStatus(HttpStatus.BAD_GATEWAY, client::metadados);
    }

    @ParameterizedTest
    @CsvSource({"422, UNPROCESSABLE_CONTENT", "500, BAD_GATEWAY", "404, BAD_GATEWAY"})
    void traduzErrosSemPropagarCorpoDoPython(int codigo, HttpStatus status) {
        stub.predicao(codigo, "{\"detail\":\"detalhe interno\"}", Duration.ZERO);
        var erro = catchThrowableOfType(() -> client.prever(dados()), ErroApi.class);
        assertThat(erro.status()).isEqualTo(status);
        assertThat(erro.getMessage()).doesNotContain("detalhe interno");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "inválido", "{}", "{\"inadimplente_previsto\":true}",
            "{\"inadimplente_previsto\":true,\"probabilidade_inadimplencia\":-1,\"faixa_risco\":\"ALTO\"}"})
    void rejeitaRespostaInvalida(String corpo) {
        stub.predicao(200, corpo, Duration.ZERO);
        comStatus(HttpStatus.BAD_GATEWAY, () -> client.prever(dados()));
    }

    @Test
    void limitaTempoDeResposta() {
        stub.predicao(200, PREDICAO, Duration.ofSeconds(1));
        var rapido = new ModeloClient(stub.url(), Duration.ofMillis(150));
        comStatus(HttpStatus.GATEWAY_TIMEOUT, () -> rapido.prever(dados()));
    }

    @Test
    void trataServidorDesligado() {
        var url = stub.url();
        stub.close();
        var desligado = new ModeloClient(url, Duration.ofSeconds(1));
        comStatus(HttpStatus.SERVICE_UNAVAILABLE, () -> desligado.prever(dados()));
    }

    @Test
    void validaCamposSemanticosDaResposta() {
        assertThat(new ResultadoModelo(true, 1.1, FaixaRisco.ALTO, List.of("A"), "1", "Aviso").completo()).isFalse();
        assertThat(new ResultadoModelo(false, Double.POSITIVE_INFINITY, FaixaRisco.ALTO, List.of("A"), "1", "Aviso").completo()).isFalse();
        assertThat(new ResultadoModelo(false, 0.1, null, List.of("A"), "1", "Aviso").completo()).isFalse();
        assertThat(new ResultadoModelo(false, 0.1, FaixaRisco.BAIXO, null, "1", "Aviso").completo()).isFalse();
        assertThat(new ResultadoModelo(false, 0.1, FaixaRisco.BAIXO, List.of(), "1", "Aviso").completo()).isFalse();
        assertThat(new ResultadoModelo(false, 0.1, FaixaRisco.BAIXO, List.of(" "), "1", "Aviso").completo()).isFalse();
        assertThat(new ResultadoModelo(false, 0.1, FaixaRisco.BAIXO, List.of("A"), null, "Aviso").completo()).isFalse();
        assertThat(new ResultadoModelo(false, 0.1, FaixaRisco.BAIXO, List.of("A"), "", "Aviso").completo()).isFalse();
        assertThat(new ResultadoModelo(false, 0.1, FaixaRisco.BAIXO, List.of("A"), "1".repeat(21), "Aviso").completo()).isFalse();
        assertThat(new ResultadoModelo(false, 0.1, FaixaRisco.BAIXO, List.of("A"), "1", null).completo()).isFalse();
        assertThat(new ResultadoModelo(false, 0.1, FaixaRisco.BAIXO, List.of("A"), "1", " ").completo()).isFalse();
    }

    private void comStatus(HttpStatus status, ThrowingCallable operacao) {
        assertThat(catchThrowableOfType(operacao, ErroApi.class).status()).isEqualTo(status);
    }
}
