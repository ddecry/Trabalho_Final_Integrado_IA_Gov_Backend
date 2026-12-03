package br.edu.unifsa.inadimplencia_api.repository;

import br.edu.unifsa.inadimplencia_api.domain.RevisaoHumana;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RevisaoHumanaRepository extends JpaRepository<RevisaoHumana, Long> {
}
