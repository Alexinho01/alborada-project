package com.test.alboradaproject.dto;

import java.math.BigDecimal;

public record CobroColumnaFila(Long id, String motivo, BigDecimal monto, String unidad) {
}
