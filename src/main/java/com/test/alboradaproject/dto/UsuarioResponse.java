package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Role;
import com.test.alboradaproject.domain.entities.Usuario;

import java.util.List;

public record UsuarioResponse(Long id, String nombre, String correo, String telefono,
                              List<String> roles, String unidad) {

    public static UsuarioResponse de(Usuario u) {
        return new UsuarioResponse(u.getId(), u.getNombre(), u.getEmail(), u.getTelefono(),
                u.getRoles().stream().map(Role::getNombre).sorted().toList(),
                u.getUnidad() == null ? null : u.getUnidad().getNombre());
    }
}
