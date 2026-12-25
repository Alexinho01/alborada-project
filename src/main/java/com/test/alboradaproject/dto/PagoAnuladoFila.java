package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Pago.Medio;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PagoAnuladoFila(Long id, LocalDateTime fecha, BigDecimal total, Medio medio, String anuladoPor,
                              LocalDateTime anuladoFecha, String motivo) {
}
