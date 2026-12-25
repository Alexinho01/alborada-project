package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Evento.Tipo;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record EventoRequest(String nombre, @NotNull Tipo tipo, LocalDate fecha, LocalDate fechaFin,
                            String encargado, Integer valor, Long unidadId) {
}
