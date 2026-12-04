package br.edu.unifsa.inadimplencia_api.web;

import org.springframework.http.HttpStatus;

import java.util.Map;

public class ErroApi extends RuntimeException {

    private final HttpStatus status;
    private final Map<String, String> campos;

    public ErroApi(HttpStatus status, String mensagem) {
        this(status, mensagem, Map.of());
    }

    public ErroApi(HttpStatus status, String mensagem, Map<String, String> campos) {
        super(mensagem);
        this.status = status;
        this.campos = Map.copyOf(campos);
    }

    public HttpStatus status() {
        return status;
    }

    public Map<String, String> campos() {
        return campos;
    }
}
