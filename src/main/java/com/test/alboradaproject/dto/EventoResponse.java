package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Evento.Tipo;

import java.time.LocalDate;
import java.util.List;

public record EventoResponse(Long id, String nombre, Tipo tipo, LocalDate fecha, LocalDate fechaFin,
                             String encargado, Integer valor, Long unidadId, String unidad,
                             boolean puedeCorregir, List<Coincidencia> coincide) {

    public record Coincidencia(Long id, String nombre, String unidad) {
    }
}
