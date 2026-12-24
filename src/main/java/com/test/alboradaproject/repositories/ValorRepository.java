package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Deuda;
import com.test.alboradaproject.domain.entities.Valor;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface ValorRepository extends JpaRepository<Valor, Long> {
    // Un solo candado hasta que termine la transacción, siempre antes que cualquier otro bloqueo: así nadie crea
    // deudas con un valor que otro está cambiando
    @Query(value = "select 1 from (select pg_advisory_xact_lock(1)) as candado", nativeQuery = true)
    int bloquearValores();

    boolean existsByTipo(Deuda.TipoDeuda tipo);

    Optional<Valor> findByTipoAndDesde(Deuda.TipoDeuda tipo, LocalDate desde);

    // Los que rigen a esa fecha, el más nuevo primero
    List<Valor> findByTipoAndDesdeLessThanEqualOrderByDesdeDesc(Deuda.TipoDeuda tipo, LocalDate hasta, Limit limite);

    Optional<Valor> findFirstByTipoAndDesdeGreaterThanOrderByDesde(Deuda.TipoDeuda tipo, LocalDate mes);

    List<Valor> findAllByOrderByDesdeDescTipoAsc();
}
