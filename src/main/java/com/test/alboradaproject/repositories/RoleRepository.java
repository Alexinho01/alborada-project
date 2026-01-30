package com.test.alboradaproject.repositories;

import com.test.alboradaproject.domain.entities.Role;
import java.util.Optional;

public interface RoleRepository {
    Optional<Role> findByNombre(String nombre);
}
