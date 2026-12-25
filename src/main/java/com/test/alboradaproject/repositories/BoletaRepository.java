package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Boleta;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface BoletaRepository extends JpaRepository<Boleta, Long> {

    Optional<Boleta> findByGastoId(Long gastoId);
}
