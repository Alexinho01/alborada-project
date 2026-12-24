package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Deuda;
import com.test.alboradaproject.domain.entities.Valor;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.Lock;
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

    // Los que rigen a esa fecha, el más nuevo primero: una propuesta sin las dos confirmaciones no cuenta
    @Query("""
            select v from Valor v
            where v.tipo = :tipo and v.desde <= :hasta
              and (v.propuestoPor is null
                   or v.confirmadoTesorero is not null and v.confirmadoResponsable is not null)
            order by v.desde desc""")
    List<Valor> rigen(Deuda.TipoDeuda tipo, LocalDate hasta, Limit limite);

    // Con bloqueo: proponer y confirmar la misma corrección se hacen en fila
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select v from Valor v
            where v.propuestoPor is not null
              and (v.confirmadoTesorero is null or v.confirmadoResponsable is null)""")
    Optional<Valor> propuestaPendiente();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Valor> findConBloqueoById(Long id);

    Optional<Valor> findFirstByTipoAndDesdeGreaterThanOrderByDesde(Deuda.TipoDeuda tipo, LocalDate mes);

    List<Valor> findAllByOrderByDesdeDescTipoAsc();
}
