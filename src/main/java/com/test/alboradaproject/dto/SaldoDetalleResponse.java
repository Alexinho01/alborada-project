package com.test.alboradaproject.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record SaldoDetalleResponse(BigDecimal saldo, List<Movimiento> movimientos) {

    public record Movimiento(Long id, LocalDateTime fecha, BigDecimal monto, String motivo) {
    }
}
