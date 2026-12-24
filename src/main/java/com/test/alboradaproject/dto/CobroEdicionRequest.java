package com.test.alboradaproject.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CobroEdicionRequest(@NotBlank String motivo, @NotNull BigDecimal monto, @NotNull LocalDate vence) {
}
