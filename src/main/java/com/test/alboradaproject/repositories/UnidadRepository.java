package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Unidad;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface UnidadRepository extends JpaRepository<Unidad, Long> {
    Optional<Unidad> findByNombre(String nombre);

    // Con bloqueo y en orden de id: dos cobros al mismo destino se hacen en fila, sin trabarse
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Unidad> findConBloqueoById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Unidad> findConBloqueoByOrderById();

    // Por consulta y no desde la entidad: tras esperar el bloqueo la copia en memoria puede ser vieja
    @Query("select u.tesorero.id from Unidad u where u.id = :id")
    Optional<Long> tesoreroDe(Long id);
}
