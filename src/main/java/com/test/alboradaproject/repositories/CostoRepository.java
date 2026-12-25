package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Costo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CostoRepository extends JpaRepository<Costo, Long> {

    List<Costo> findByCobroIdOrderById(Long cobroId);
}
