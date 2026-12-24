package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Beneficiario;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface BeneficiarioRepository extends JpaRepository<Beneficiario, Long> {
    boolean existsByRut(String rut);

    // Con bloqueo para que dos cambios simultáneos no dejen tres apoderados ni ninguno
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Beneficiario> findConBloqueoById(Long id);
}
