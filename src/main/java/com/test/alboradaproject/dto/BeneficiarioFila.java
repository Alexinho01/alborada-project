package com.test.alboradaproject.dto;

import java.math.BigDecimal;

public record BeneficiarioFila(Long id, String nombre, String unidad, boolean activo,
                               Long credencialesPagadas, BigDecimal deudaPendiente) {
    public BeneficiarioFila(Long id, String nombre, String unidad, boolean activo) {
        this(id, nombre, unidad, activo, 0L, null);
    }
}
