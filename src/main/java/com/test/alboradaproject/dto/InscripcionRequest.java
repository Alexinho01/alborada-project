package com.test.alboradaproject.dto;

import jakarta.validation.Valid;

import java.time.LocalDate;

public record InscripcionRequest(String nombre, String rut, LocalDate fechaNacimiento, String direccion,
                                 Long unidadId, @Valid ApoderadoRequest apoderado) {
}
