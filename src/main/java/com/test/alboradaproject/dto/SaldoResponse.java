package com.test.alboradaproject.dto;

import java.math.BigDecimal;

public record SaldoResponse(Long beneficiarioId, String nombre, String unidad, BigDecimal saldo) {
}
