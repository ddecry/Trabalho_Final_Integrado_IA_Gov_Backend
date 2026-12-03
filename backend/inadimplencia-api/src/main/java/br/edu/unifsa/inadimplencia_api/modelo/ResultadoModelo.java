package br.edu.unifsa.inadimplencia_api.modelo;

import br.edu.unifsa.inadimplencia_api.domain.FaixaRisco;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record ResultadoModelo(
        @JsonProperty("inadimplente_previsto") Boolean inadimplentePrevisto,
        @JsonProperty("probabilidade_inadimplencia") Double probabilidade,
        @JsonProperty("faixa_risco") FaixaRisco faixaRisco,
        @JsonProperty("principais_fatores") List<String> fatores,
        @JsonProperty("versao_modelo") String versaoModelo,
        String aviso) {

    boolean completo() {
        return inadimplentePrevisto != null && probabilidade != null && Double.isFinite(probabilidade)
                && probabilidade >= 0 && probabilidade <= 1 && faixaRisco != null
                && fatores != null && !fatores.isEmpty() && fatores.stream().allMatch(fator -> fator != null && !fator.isBlank())
                && versaoModelo != null && !versaoModelo.isBlank() && versaoModelo.length() <= 20
                && aviso != null && !aviso.isBlank();
    }
}
