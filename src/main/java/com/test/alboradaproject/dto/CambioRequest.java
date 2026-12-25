package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Cambio.Tipo;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

// Un cambio de unidad va sin fecha ni unidad: la siguiente la sabe el servidor
public record CambioRequest(@NotNull Tipo tipo, LocalDate desde) {
}
