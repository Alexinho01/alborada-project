package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Deuda;
import com.test.alboradaproject.domain.entities.Valor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface ValorRepository extends JpaRepository<Valor, Long> {
    boolean existsByTipo(Deuda.TipoDeuda tipo);

    Optional<Valor> findByTipoAndDesde(Deuda.TipoDeuda tipo, LocalDate desde);

    // El vigente en un mes
    Optional<Valor> findFirstByTipoAndDesdeLessThanEqualOrderByDesdeDesc(Deuda.TipoDeuda tipo, LocalDate mes);

    Optional<Valor> findFirstByTipoAndDesdeGreaterThanOrderByDesde(Deuda.TipoDeuda tipo, LocalDate mes);

    List<Valor> findAllByOrderByDesdeDescTipoAsc();
}
