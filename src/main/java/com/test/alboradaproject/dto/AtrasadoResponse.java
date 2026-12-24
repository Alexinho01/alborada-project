package com.test.alboradaproject.dto;

import java.math.BigDecimal;
import java.util.List;

public record AtrasadoResponse(Long beneficiarioId, Long usuarioId, String nombre, String unidad,
                               BigDecimal total, List<DeudaDetalleResponse> deudas) {
}
