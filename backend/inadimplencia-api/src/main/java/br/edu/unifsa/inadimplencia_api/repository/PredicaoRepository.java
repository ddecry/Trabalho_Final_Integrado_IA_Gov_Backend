package br.edu.unifsa.inadimplencia_api.repository;

import br.edu.unifsa.inadimplencia_api.domain.Predicao;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface PredicaoRepository extends JpaRepository<Predicao, Long>, JpaSpecificationExecutor<Predicao> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Predicao p where p.id = :id")
    Optional<Predicao> bloquear(Long id);
}
