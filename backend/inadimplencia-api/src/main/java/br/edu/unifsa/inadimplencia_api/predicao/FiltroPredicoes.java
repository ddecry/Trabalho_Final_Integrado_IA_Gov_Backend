package br.edu.unifsa.inadimplencia_api.predicao;

import br.edu.unifsa.inadimplencia_api.domain.FaixaRisco;
import br.edu.unifsa.inadimplencia_api.domain.Predicao;
import br.edu.unifsa.inadimplencia_api.web.ErroApi;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.ArrayList;

public record FiltroPredicoes(Instant inicio, Instant fim, Long usuarioId, FaixaRisco faixaRisco) {

    public FiltroPredicoes {
        if (inicio != null && fim != null && !inicio.isBefore(fim)) {
            throw new ErroApi(HttpStatus.BAD_REQUEST, "O início do período deve ser anterior ao fim.");
        }
        if (usuarioId != null && usuarioId <= 0) {
            throw new ErroApi(HttpStatus.BAD_REQUEST, "O identificador do usuário deve ser positivo.");
        }
    }

    Specification<Predicao> consulta(Long analiseId, Long usuarioPermitido) {
        return (predicao, consulta, filtros) -> {
            var condicoes = new ArrayList<Predicate>();
            if (usuarioPermitido != null) {
                condicoes.add(filtros.equal(predicao.get("usuario").get("id"), usuarioPermitido));
            }
            if (analiseId != null) {
                condicoes.add(filtros.equal(predicao.get("analise").get("id"), analiseId));
            }
            if (inicio != null) {
                condicoes.add(filtros.greaterThanOrEqualTo(predicao.get("criadoEm"), inicio));
            }
            if (fim != null) {
                condicoes.add(filtros.lessThan(predicao.get("criadoEm"), fim));
            }
            if (faixaRisco != null) {
                condicoes.add(filtros.equal(predicao.get("faixaRisco"), faixaRisco));
            }
            return filtros.and(condicoes);
        };
    }
}
