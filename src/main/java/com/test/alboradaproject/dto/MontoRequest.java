package com.test.alboradaproject.dto;

import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record MontoRequest(@NotNull BigDecimal monto) {
}
