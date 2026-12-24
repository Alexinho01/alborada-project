package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Beneficiario;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface BeneficiarioRepository extends JpaRepository<Beneficiario, Long> {
    boolean existsByRut(String rut);

    // En orden, para que dos procesos simultáneos no se traben entre sí
    @Query("select b.id from Beneficiario b where b.activo = true order by b.id")
    List<Long> idsActivos();

    // Con bloqueo para que dos cambios simultáneos no dejen tres apoderados ni ninguno
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Beneficiario> findConBloqueoById(Long id);
}
