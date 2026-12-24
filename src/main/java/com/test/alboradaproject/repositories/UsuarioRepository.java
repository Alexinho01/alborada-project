package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Usuario;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    Optional<Usuario> findByEmail(String email);
    Optional<Usuario> findByTelefono(String telefono);

    // Con bloqueo para que intentos simultáneos no se salten el límite
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Usuario> findParaEntrarByEmail(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Usuario> findParaEntrarByTelefono(String telefono);

    boolean existsByRolesNombre(String nombre);
}
