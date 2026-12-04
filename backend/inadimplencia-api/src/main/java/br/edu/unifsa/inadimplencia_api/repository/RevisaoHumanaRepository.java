package br.edu.unifsa.inadimplencia_api.repository;

import br.edu.unifsa.inadimplencia_api.domain.RevisaoHumana;
import br.edu.unifsa.inadimplencia_api.domain.StatusRevisao;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RevisaoHumanaRepository extends JpaRepository<RevisaoHumana, Long> {
    boolean existsByPredicaoId(Long predicaoId);

    Optional<RevisaoHumana> findFirstByPredicaoIdOrderByCriadoEmDescIdDesc(Long predicaoId);

    List<RevisaoHumana> findByPredicaoIdInOrderByCriadoEmDescIdDesc(Collection<Long> predicaoIds);

    Page<RevisaoHumana> findByStatus(StatusRevisao status, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from RevisaoHumana r where r.id = :id")
    Optional<RevisaoHumana> bloquear(Long id);
}
