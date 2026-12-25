package com.test.alboradaproject.dto;

import java.time.LocalDate;
import java.util.List;

public record MisDatosResponse(String nombre, String rut, String correo, String telefono,
                               List<Hijo> beneficiarios) {

    public record Hijo(Long id, String nombre, String rut, LocalDate fechaNacimiento, String nacionalidad,
                       String genero, String nombreSocial, String direccion, boolean completo) {
    }
}
