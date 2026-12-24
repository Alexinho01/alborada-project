package com.test.alboradaproject.dto;

import java.time.LocalDate;

public record InscripcionRequest(String nombre, String rut, LocalDate fechaNacimiento, String direccion) {
}
