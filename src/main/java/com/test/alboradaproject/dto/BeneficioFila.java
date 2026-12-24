package com.test.alboradaproject.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record BeneficioFila(Long id, String nombre, BigDecimal valorVenta, int obligatorias, LocalDate vence,
                            String unidad) {
}
