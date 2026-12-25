package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Transferencia;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface TransferenciaRepository extends JpaRepository<Transferencia, Long> {

    Optional<Transferencia> findByUnidadIdAndMes(Long unidadId, String mes);

    boolean existsByUnidadIdAndMes(Long unidadId, String mes);

    @Query("select coalesce(sum(t.monto), 0) from Transferencia t where t.unidad.id = :unidadId")
    long transferido(Long unidadId);
}
