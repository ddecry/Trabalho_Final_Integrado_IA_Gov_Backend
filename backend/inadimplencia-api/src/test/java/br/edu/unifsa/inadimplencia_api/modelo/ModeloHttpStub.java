package br.edu.unifsa.inadimplencia_api.modelo;

import com.sun.net.httpserver.HttpServer;
import tools.jackson.databind.JsonNode;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

import static br.edu.unifsa.inadimplencia_api.DadosTeste.JSON;

public final class ModeloHttpStub implements AutoCloseable {
    public static final String PREDICAO = """
            {"inadimplente_previsto":true,"probabilidade_inadimplencia":0.78,"faixa_risco":"ALTO",
             "principais_fatores":["Atraso recente"],"versao_modelo":"1.1.0","aviso":"Apenas apoio à decisão."}
            """;
    public static final String METADADOS = """
            {"metadata":{"versao_modelo":"1.1.0"},"schema":{"campos_obrigatorios":{}}}
            """;

    private final HttpServer server;
    private final AtomicReference<Resposta> predicao = new AtomicReference<>(new Resposta(200, PREDICAO, Duration.ZERO));
    private final AtomicReference<Resposta> metadados = new AtomicReference<>(new Resposta(200, METADADOS, Duration.ZERO));
    private final AtomicReference<Chamada> ultimaPredicao = new AtomicReference<>();

    public ModeloHttpStub() {
        try {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/predict", exchange -> {
                try (exchange) {
                    ultimaPredicao.set(new Chamada(exchange.getRequestMethod(), exchange.getRequestHeaders().getFirst("Content-Type"),
                            JSON.readTree(exchange.getRequestBody())));
                    enviar(exchange, predicao.get());
                }
            });
            server.createContext("/metadata", exchange -> {
                try (exchange) {
                    enviar(exchange, metadados.get());
                }
            });
            server.start();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    public Chamada ultimaPredicao() {
        return ultimaPredicao.get();
    }

    public void predicao(int status, String corpo, Duration atraso) {
        predicao.set(new Resposta(status, corpo, atraso));
    }

    public void metadados(int status, String corpo) {
        metadados.set(new Resposta(status, corpo, Duration.ZERO));
    }

    private void enviar(com.sun.net.httpserver.HttpExchange exchange, Resposta resposta) throws IOException {
        try {
            if (!resposta.atraso().isZero()) {
                Thread.sleep(resposta.atraso());
            }
            byte[] corpo = resposta.corpo().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(resposta.status(), corpo.length == 0 ? -1 : corpo.length);
            if (corpo.length > 0) {
                exchange.getResponseBody().write(corpo);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public void close() {
        server.stop(0);
    }

    private record Resposta(int status, String corpo, Duration atraso) {}
    public record Chamada(String metodo, String tipo, JsonNode dados) {}
}
