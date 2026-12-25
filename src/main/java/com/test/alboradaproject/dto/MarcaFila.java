package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Asistencia.Marca;

import java.time.LocalDate;

public record MarcaFila(Long beneficiarioId, LocalDate fecha, Marca marca) {
}
