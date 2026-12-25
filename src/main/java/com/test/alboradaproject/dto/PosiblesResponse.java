package com.test.alboradaproject.dto;

import java.time.LocalDate;
import java.util.List;

public record PosiblesResponse(List<Unidad> unidades, List<OpcionResponse> apoderados,
                               List<Evento> eventos) {

    public record Unidad(Long unidadId, String unidad, List<OpcionResponse> beneficiarios) {
    }

    public record Evento(Long id, String nombre, String unidad, LocalDate fecha, LocalDate fechaFin) {
    }
}
