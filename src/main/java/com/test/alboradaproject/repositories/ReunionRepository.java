package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Reunion;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface ReunionRepository extends JpaRepository<Reunion, Long> {

    Optional<Reunion> findByUnidadIdAndFecha(Long unidadId, LocalDate fecha);

    List<Reunion> findByUnidadIdAndFechaBetweenOrderByFecha(Long unidadId, LocalDate desde, LocalDate hasta);
}
