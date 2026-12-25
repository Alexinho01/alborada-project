package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Role;
import com.test.alboradaproject.domain.entities.Usuario;

import java.util.List;

public record UsuarioResponse(Long id, String nombre, String correo, String telefono,
                              List<String> roles, Long unidadId, String unidad, Estado estado) {

    public enum Estado {
        ACTIVA, SIN_CONTRASENA, DESACTIVADA
    }

    public static UsuarioResponse de(Usuario u) {
        Estado estado = !u.isActivo() ? Estado.DESACTIVADA
                : u.getContrasena() == null ? Estado.SIN_CONTRASENA : Estado.ACTIVA;
        return new UsuarioResponse(u.getId(), u.getNombre(), u.getEmail(), u.getTelefono(),
                u.getRoles().stream().map(Role::getNombre).sorted().toList(),
                u.getUnidad() == null ? null : u.getUnidad().getId(),
                u.getUnidad() == null ? null : u.getUnidad().getNombre(), estado);
    }
}
