package br.edu.unifsa.inadimplencia_api.web;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

class PaginaTest {
    @Test
    void usaOrdenacaoEstavelERetornaMetadados() {
        var req = Pagina.requisicao(2, 10);
        assertThat(req.getSort().getOrderFor("criadoEm").getDirection()).isEqualTo(Sort.Direction.DESC);
        assertThat(req.getSort().getOrderFor("id").getDirection()).isEqualTo(Sort.Direction.DESC);
        assertThat(Pagina.de(new PageImpl<>(List.of("item"), req, 21)))
                .isEqualTo(new Pagina<>(List.of("item"), 2, 10, 21, 3));
    }

    @ParameterizedTest
    @CsvSource({"-1,20", "0,0", "0,101", "2000000000,100"})
    void rejeitaPaginasInvalidas(int indice, int tamanho) {
        assertThat(catchThrowableOfType(() -> Pagina.requisicao(indice, tamanho), ErroApi.class).status())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }
}
