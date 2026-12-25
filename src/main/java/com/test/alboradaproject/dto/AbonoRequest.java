package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Pago.Medio;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record AbonoRequest(@NotNull Long deudaId, @NotNull BigDecimal monto, @NotNull Medio medio) {
}
