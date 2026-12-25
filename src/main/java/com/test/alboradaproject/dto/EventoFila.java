package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Evento.Tipo;

import java.time.LocalDate;

public record EventoFila(Long id, String nombre, Tipo tipo, LocalDate fecha, LocalDate fechaFin, String encargado,
                         Integer valor, Long unidadId, String unidad) {

    // El último día que ocupa
    public LocalDate hasta() {
        return fechaFin == null ? fecha : fechaFin;
    }
}
