package com.test.alboradaproject.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record BeneficioResponse(Long id, String nombre, BigDecimal valorVenta, int obligatorias, LocalDate vence,
                                String unidad, long personas, long pagaron, BigDecimal alGrupo, BigDecimal aSaldos,
                                boolean anulado) {
}
