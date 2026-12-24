package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Pago.Medio;
import jakarta.validation.constraints.*;

public record VentaRequest(@NotNull Long beneficiarioId, @NotNull @Min(1) @Max(10000) Integer vendidas,
                           @NotNull Medio medio) {
}
