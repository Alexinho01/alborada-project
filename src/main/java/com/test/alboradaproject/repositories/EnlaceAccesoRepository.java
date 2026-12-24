package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.EnlaceAcceso;
import com.test.alboradaproject.domain.entities.Usuario;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface EnlaceAccesoRepository extends JpaRepository<EnlaceAcceso, Long> {
    // El bloqueo evita que dos peticiones simultáneas usen el mismo enlace
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<EnlaceAcceso> findByCodigo(String codigo);

    List<EnlaceAcceso> findByUsuarioAndUsadoFalse(Usuario usuario);
}
