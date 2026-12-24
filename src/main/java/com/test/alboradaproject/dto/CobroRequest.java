package com.test.alboradaproject.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

// El destino es una unidad o todo el grupo, nunca por omisión
public record CobroRequest(@NotBlank String motivo, @NotNull BigDecimal monto, @NotNull LocalDate vence,
                           Long unidadId, Boolean todoElGrupo) {
}
