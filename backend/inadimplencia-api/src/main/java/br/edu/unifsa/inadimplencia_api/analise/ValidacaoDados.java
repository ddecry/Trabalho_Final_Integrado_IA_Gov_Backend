package br.edu.unifsa.inadimplencia_api.analise;

import br.edu.unifsa.inadimplencia_api.web.ErroApi;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class ValidacaoDados {

    private final JsonNode regras;
    private final Clock relogio;

    public ValidacaoDados(ObjectMapper json, Clock relogio) throws IOException {
        try (var origem = new ClassPathResource("quality_rules.json").getInputStream()) {
            this.regras = json.readTree(origem).required("regras");
        }
        this.relogio = relogio;
    }

    public List<String> validar(JsonNode dados, String referencia) {
        var erros = new LinkedHashMap<String, String>();
        dados.propertyNames().stream()
                .filter(campo -> !regras.has(campo))
                .forEach(campo -> erros.put("dados." + campo, "Campo não permitido."));

        for (var entrada : regras.properties()) {
            String campo = entrada.getKey();
            String erro = validarCampo(dados.get(campo), entrada.getValue());
            if (erro != null) {
                erros.put("dados." + campo, erro);
            }
        }

        var alertas = new ArrayList<String>();
        avaliarReferencia(referencia, erros, alertas);
        if (!erros.isEmpty()) {
            throw new ErroApi(HttpStatus.UNPROCESSABLE_CONTENT, "Os dados da análise são inválidos.", erros);
        }
        alertas.addAll(alertasConsistencia(dados));
        return List.copyOf(alertas);
    }

    public List<String> alertas(JsonNode dados, String referencia) {
        var alertas = new ArrayList<String>();
        avaliarReferencia(referencia, new LinkedHashMap<>(), alertas);
        alertas.addAll(alertasConsistencia(dados));
        return List.copyOf(alertas);
    }

    private String validarCampo(JsonNode valor, JsonNode regra) {
        if (valor == null || valor.isNull()) {
            return "Campo obrigatório.";
        }
        if (!valor.isNumber() || !Double.isFinite(valor.asDouble())) {
            return "Informe um número finito.";
        }
        if ("inteiro".equals(regra.path("tipo").asString()) && !valor.isIntegralNumber()) {
            return "Informe um número inteiro.";
        }
        var numero = valor.decimalValue();
        if (regra.has("min") && numero.compareTo(regra.path("min").decimalValue()) < 0) {
            return "Valor mínimo: " + regra.path("min").asString() + ".";
        }
        if (regra.has("max") && numero.compareTo(regra.path("max").decimalValue()) > 0) {
            return "Valor máximo: " + regra.path("max").asString() + ".";
        }
        if (regra.has("valores") && regra.path("valores").valueStream()
                .noneMatch(opcao -> numero.compareTo(opcao.decimalValue()) == 0)) {
            return "Use um dos valores permitidos: " + regra.path("valores") + ".";
        }
        return null;
    }

    private void avaliarReferencia(String referencia, Map<String, String> erros, List<String> alertas) {
        if (referencia == null) {
            return;
        }
        try {
            if (!referencia.matches("[0-9]{4}-[0-9]{2}") || referencia.startsWith("0000")) {
                throw new DateTimeException("Formato inválido");
            }
            long meses = ChronoUnit.MONTHS.between(YearMonth.parse(referencia), YearMonth.now(relogio));
            if (meses < 0) {
                erros.put("dataReferencia", "O mês de referência está no futuro.");
            } else if (meses > 2) {
                alertas.add("Dados com " + meses + " meses de atraso.");
            }
        } catch (DateTimeException e) {
            erros.put("dataReferencia", "Use o formato AAAA-MM.");
        }
    }

    private List<String> alertasConsistencia(JsonNode dados) {
        var alertas = new ArrayList<String>();
        for (int mes = 1; mes <= 6; mes++) {
            String fatura = "BILL_AMT" + mes;
            if (dados.path(fatura).asDouble() < 0) {
                alertas.add(fatura + ": fatura negativa (saldo credor).");
            }
        }
        for (int mes = 1; mes < 6; mes++) {
            String status = mes == 1 ? "PAY_0" : "PAY_" + mes;
            int atraso = dados.path(status).asInt();
            if (atraso == -1 && dados.path("PAY_AMT" + mes).asDouble() == 0
                    && dados.path("BILL_AMT" + (mes + 1)).asDouble() > 0) {
                alertas.add(status + ": pagamento em dia informado sem quitação da fatura anterior.");
            }
            if (atraso >= 2 && dados.path("PAY_" + (mes + 1)).asInt() < atraso - 1) {
                alertas.add(status + ": atraso cresceu mais de um mês.");
            }
        }
        return alertas;
    }
}
