package br.edu.unifsa.inadimplencia_api.web;

import java.util.Map;

public record RespostaErro(String mensagem, Map<String, String> campos) {
    public RespostaErro(String mensagem) {
        this(mensagem, Map.of());
    }
}
