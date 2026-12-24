package com.test.alboradaproject.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record SaldoRequest(@NotNull Long beneficiarioId, @NotNull BigDecimal monto,
                           @NotBlank @Size(max = 500) String motivo) {
}
