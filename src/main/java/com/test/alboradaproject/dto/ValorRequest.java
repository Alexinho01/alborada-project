package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Deuda;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record ValorRequest(@NotNull Deuda.TipoDeuda tipo, @NotNull BigDecimal monto, @NotBlank String mes) {
}
