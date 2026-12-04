package br.edu.unifsa.inadimplencia_api.modelo;

import br.edu.unifsa.inadimplencia_api.web.ErroApi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;

import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.function.Supplier;

@Component
public class ModeloClient {
    private final RestClient http;

    public ModeloClient(@Value("${app.modelo.url:http://127.0.0.1:8000}") String url,
                        @Value("${app.modelo.timeout:5s}") Duration timeout) {
        var cliente = HttpClient.newBuilder().connectTimeout(timeout).build();
        var requisicoes = new JdkClientHttpRequestFactory(cliente);
        requisicoes.setReadTimeout(timeout);
        this.http = RestClient.builder().baseUrl(url).requestFactory(requisicoes).build();
    }

    public ResultadoModelo prever(JsonNode dados) {
        var resposta = consultar(() -> http.post().uri("/predict").contentType(MediaType.APPLICATION_JSON)
                .body(dados).retrieve().body(ResultadoModelo.class));
        if (resposta == null || !resposta.completo()) {
            throw respostaInvalida();
        }
        return resposta;
    }

    public JsonNode metadados() {
        var resposta = consultar(() -> http.get().uri("/metadata").retrieve().body(JsonNode.class));
        if (resposta == null || !resposta.path("schema").isObject()) {
            throw respostaInvalida();
        }
        var versao = resposta.path("metadata").path("versao_modelo");
        if (!versao.isString() || versao.asString().isBlank()) {
            throw respostaInvalida();
        }
        return resposta;
    }

    private <T> T consultar(Supplier<T> requisicao) {
        try {
            return requisicao.get();
        } catch (ResourceAccessException e) {
            for (Throwable causa = e.getCause(); causa != null; causa = causa.getCause()) {
                if (causa instanceof HttpTimeoutException) {
                    throw new ErroApi(HttpStatus.GATEWAY_TIMEOUT, "O modelo demorou para responder. Tente novamente.");
                }
            }
            throw new ErroApi(HttpStatus.SERVICE_UNAVAILABLE, "O serviço de predição está indisponível.");
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 422) {
                throw new ErroApi(HttpStatus.UNPROCESSABLE_CONTENT, "O modelo rejeitou os dados. Confira o schema em /modelo/metadados.");
            }
            throw respostaInvalida();
        } catch (RestClientException e) {
            throw respostaInvalida();
        }
    }

    private ErroApi respostaInvalida() {
        return new ErroApi(HttpStatus.BAD_GATEWAY, "O serviço de predição devolveu uma resposta inválida.");
    }
}
