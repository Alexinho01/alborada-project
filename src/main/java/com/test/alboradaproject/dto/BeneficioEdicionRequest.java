package com.test.alboradaproject.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record BeneficioEdicionRequest(@NotBlank String nombre, @NotNull LocalDate vence) {
}
