package br.edu.unifsa.inadimplencia_api.repository;

import br.edu.unifsa.inadimplencia_api.domain.Predicao;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PredicaoRepository extends JpaRepository<Predicao, Long> {
}
