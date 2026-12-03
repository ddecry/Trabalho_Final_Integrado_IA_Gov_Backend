package br.edu.unifsa.inadimplencia_api.analise;

import br.edu.unifsa.inadimplencia_api.web.ErroApi;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;

import static br.edu.unifsa.inadimplencia_api.DadosTeste.*;
import static org.assertj.core.api.Assertions.*;

class ValidacaoDadosTest {
    private final ValidacaoDados validacao = new ValidacaoDados(JSON, RELOGIO);

    ValidacaoDadosTest() throws Exception {
    }

    @Test
    void aceitaFronteirasDoContrato() {
        var caso = dados().put("LIMIT_BAL", 1).put("AGE", 100).put("EDUCATION", 4)
                .put("MARRIAGE", 3).put("PAY_0", -2).put("PAY_6", 9).put("PAY_AMT1", 0);
        assertThat(validacao.validar(caso, "2026-10")).isEmpty();
        assertThat(validacao.validar(caso.put("AGE", 18), null)).isEmpty();
    }

    @Test
    void rejeitaCamposExtrasEAgrupaErrosDeTipoDominioEObrigatoriedade() {
        var caso = dados().put("LIMIT_BAL", 0.5).put("AGE", 101).put("ID", 42).put("SEX", 1)
                .put("EDUCATION", 5).put("MARRIAGE", true).put("PAY_0", 1.5).put("PAY_AMT6", -1)
                .put("PAY_1", 0).putNull("BILL_AMT5");
        caso.remove("PAY_6");
        var erro = catchThrowableOfType(() -> validacao.validar(caso, "2027-01"), ErroApi.class);
        assertThat(erro.status()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(erro.campos()).containsOnlyKeys("dados.ID", "dados.SEX", "dados.PAY_1", "dados.LIMIT_BAL",
                "dados.AGE", "dados.EDUCATION", "dados.MARRIAGE", "dados.PAY_0", "dados.PAY_AMT6",
                "dados.BILL_AMT5", "dados.PAY_6", "dataReferencia");
        assertThat(erro.campos().get("dataReferencia")).contains("futuro");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "2026-1", "2026-00", "2026-13", "2026-01-01", "0000-12"})
    void exigeMesCanonico(String mes) {
        var erro = catchThrowableOfType(() -> validacao.validar(dados(), mes), ErroApi.class);
        assertThat(erro.campos()).containsEntry("dataReferencia", "Use o formato AAAA-MM.");
    }

    @Test
    void sinalizaSaldoCredorPagamentosInconsistentesEAtrasoSemRejeitar() {
        var caso = dados().put("BILL_AMT1", -100).put("PAY_AMT1", 0).put("PAY_2", 3);
        assertThat(validacao.validar(caso, "2026-09")).hasSize(4)
                .anyMatch(aviso -> aviso.contains("3 meses"))
                .anyMatch(aviso -> aviso.contains("saldo credor"))
                .anyMatch(aviso -> aviso.contains("sem quitação"))
                .anyMatch(aviso -> aviso.contains("cresceu"));
        assertThat(validacao.alertas(caso, "2026-09")).isEqualTo(validacao.validar(caso, "2026-09"));
    }

    @Test
    void rejeitaStringNumericaENumeroNaoFinito() {
        var caso = dados().put("LIMIT_BAL", Double.POSITIVE_INFINITY).put("PAY_AMT2", "100");
        assertThat(catchThrowableOfType(() -> validacao.validar(caso, null), ErroApi.class).campos())
                .containsOnlyKeys("dados.LIMIT_BAL", "dados.PAY_AMT2");
    }
}
