package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Role;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface RoleRepository extends JpaRepository<Role, Long> {
    Optional<Role> findByNombre(String nombre);

    // Con bloqueo: quitar administradores se hace en fila
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Role> findConBloqueoByNombre(String nombre);
}
