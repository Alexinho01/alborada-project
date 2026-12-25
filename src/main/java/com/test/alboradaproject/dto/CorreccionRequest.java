package com.test.alboradaproject.dto;

import java.time.LocalDate;

// Los datos de la inscripción que se pueden corregir
public record CorreccionRequest(String nombre, String rut, LocalDate fechaNacimiento, String direccion) {
}
