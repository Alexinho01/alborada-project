package com.test.alboradaproject.dto;

import java.math.BigDecimal;

public record SaldoDisponibleResponse(Long beneficiarioId, String nombre, BigDecimal saldo) {
}
