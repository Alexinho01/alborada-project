package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Asistencia.Marca;

import java.time.LocalDate;
import java.util.List;

public record AsistenciaResponse(Long unidadId, List<Dia> reuniones, List<Persona> beneficiarios) {

    public record Dia(LocalDate fecha, boolean huboActividad) {
    }

    public record Anotada(LocalDate fecha, Marca marca) {
    }

    // porcentaje va vacío si no tiene marcas en el período
    public record Persona(Long id, String nombre, List<Anotada> marcas, int total, Integer porcentaje) {
    }
}
