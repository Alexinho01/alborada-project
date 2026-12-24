package com.test.alboradaproject.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.Set;

public record UsuarioRequest(
        @NotBlank String nombre,
        @Email String correo,
        String telefono,
        @NotEmpty Set<String> roles,
        Long unidadId) {
}
