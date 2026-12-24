package com.test.alboradaproject.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

public record BeneficioRequest(@NotBlank String nombre, @NotNull BigDecimal valorVenta,
                               @NotNull @Min(0) @Max(100) Integer obligatorias, @NotNull LocalDate vence,
                               Long unidadId, Boolean todoElGrupo) {
}
