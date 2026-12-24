package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Pago.Medio;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record PagoResponse(Long id, LocalDateTime fecha, BigDecimal total, Medio medio,
                           List<DeudaResponse> deudas) {
}
