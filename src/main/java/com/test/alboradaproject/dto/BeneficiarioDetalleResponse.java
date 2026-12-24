package com.test.alboradaproject.dto;

import java.time.LocalDate;
import java.util.List;

// De los apoderados solo el nombre: sin correo ni teléfono
public record BeneficiarioDetalleResponse(Long id, String nombre, UnidadResponse unidad, boolean activo,
                                          boolean credencialPagada, String rut, LocalDate fechaNacimiento,
                                          String direccion, List<Apoderado> apoderados) {
    public record Apoderado(Long id, String nombre) {
    }
}
