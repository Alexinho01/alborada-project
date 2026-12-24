package com.test.alboradaproject.dto;

import java.math.BigDecimal;

// Sin RUT, dirección ni fecha de nacimiento
public record BeneficiarioResumenResponse(Long id, String nombre, String unidad, boolean activo,
                                          boolean credencialPagada, BigDecimal deudaPendiente) {
}
