package com.test.alboradaproject.dto;

import java.math.BigDecimal;

public record BeneficiarioFila(Long id, String nombre, String unidad, boolean activo,
                               Long credencialesPagadas, BigDecimal deudaPendiente) {
}
