package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Pago.Medio;
import jakarta.validation.constraints.NotNull;

import java.util.List;

// Sin montos: el total lo calcula el servidor
public record PagoRequest(Long beneficiarioId, Long usuarioId, List<@NotNull Long> deudaIds,
                          String adelantarHasta, @NotNull Medio medio) {
}
