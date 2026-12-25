package com.test.alboradaproject.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;

public record MisDatosRequest(String nombre, String rut, @Email String correo, String telefono, String contrasena,
                              List<@Valid @NotNull Hijo> beneficiarios) {

    public record Hijo(@NotNull Long id, String nombre, String rut, LocalDate fechaNacimiento, String nacionalidad,
                       String genero, String nombreSocial, String direccion) {
    }
}
