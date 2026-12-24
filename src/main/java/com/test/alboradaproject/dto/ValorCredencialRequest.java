package com.test.alboradaproject.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ValorCredencialRequest(@NotNull BigDecimal monto, @NotBlank @Size(max = 500) String motivo) {
}
