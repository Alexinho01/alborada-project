package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Beneficiario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface BeneficiarioRepository extends JpaRepository<Beneficiario, Long> {
    boolean existsByRut(String rut);
}
