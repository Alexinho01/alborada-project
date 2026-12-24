package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Usuario;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    Optional<Usuario> findByEmail(String email);
    Optional<Usuario> findByTelefono(String telefono);

    // Con bloqueo: los cambios simultáneos sobre una cuenta se hacen en fila
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Usuario> findConBloqueoByEmail(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Usuario> findConBloqueoByTelefono(String telefono);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Usuario> findConBloqueoById(Long id);

    @Query("""
            select distinct u.id from Usuario u join u.roles r
            where u.activo = true and r.nombre in ('ROLE_RESPONSABLE_GRUPO', 'ROLE_ASISTENTE_GRUPO',
                'ROLE_RESPONSABLE_UNIDAD', 'ROLE_ASISTENTE_UNIDAD')
            order by u.id""")
    List<Long> idsDirigentesActivos();

    boolean existsByRolesNombre(String nombre);
}
