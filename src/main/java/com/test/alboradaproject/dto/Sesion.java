package com.test.alboradaproject.dto;

import org.springframework.security.core.Authentication;

import java.io.Serializable;

// Lo único que queda del usuario en la sesión
public record Sesion(Long id, String nombre) implements Serializable {
    // La sesión tiene una sola autoridad: el rol activo
    public static String rol(Authentication auth) {
        return auth.getAuthorities().iterator().next().getAuthority();
    }
}
