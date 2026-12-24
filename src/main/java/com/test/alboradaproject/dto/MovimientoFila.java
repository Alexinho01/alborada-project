package com.test.alboradaproject.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record MovimientoFila(Long cobroId, Long beneficiarioId, BigDecimal monto, String motivo,
                             LocalDateTime fecha, Long pagoId) {
}
