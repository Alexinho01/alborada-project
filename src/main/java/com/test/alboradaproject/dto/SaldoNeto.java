package com.test.alboradaproject.dto;

import java.math.BigDecimal;

// Cuánto suma un grupo de movimientos
public record SaldoNeto(Long beneficiarioId, Long cobroId, BigDecimal monto) {
}
