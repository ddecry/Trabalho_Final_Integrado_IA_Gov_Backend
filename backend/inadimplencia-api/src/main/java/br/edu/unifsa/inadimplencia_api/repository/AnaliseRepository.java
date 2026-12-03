package br.edu.unifsa.inadimplencia_api.repository;

import br.edu.unifsa.inadimplencia_api.domain.Analise;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface AnaliseRepository extends JpaRepository<Analise, Long> {
    Optional<Analise> findByIdAndExcluidoEmIsNull(Long id);

    Page<Analise> findByExcluidoEmIsNull(Pageable pageable);

    Page<Analise> findByUsuarioIdAndExcluidoEmIsNull(Long usuarioId, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Analise a where a.id = :id and a.excluidoEm is null")
    Optional<Analise> bloquearAtiva(Long id);
}
