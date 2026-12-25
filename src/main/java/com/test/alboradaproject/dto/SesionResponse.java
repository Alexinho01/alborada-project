package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Role;
import com.test.alboradaproject.domain.entities.Usuario;

import java.util.List;

public record SesionResponse(Long id, String nombre, String correo, String telefono,
                             String rol, List<String> roles, String unidad, boolean faltanDatos) {

    public static SesionResponse de(Usuario u, String rol, boolean faltanDatos) {
        return new SesionResponse(u.getId(), u.getNombre(), u.getEmail(), u.getTelefono(), rol,
                u.getRoles().stream().map(Role::getNombre).sorted().toList(),
                u.getUnidad() == null ? null : u.getUnidad().getNombre(), faltanDatos);
    }
}
