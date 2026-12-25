package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Costo.Pagan;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

// El precio no se pide: lo calcula el servidor
public record CampamentoRequest(@NotBlank String nombre, @NotNull LocalDate vence, Integer dirigentes,
                                @NotEmpty @Size(max = 20) List<@NotNull @Valid Costo> costos,
                                @NotEmpty List<@NotNull Long> beneficiarioIds, List<@NotNull Long> usuarioIds,
                                Long eventoId) {

    // En un costo por persona y día la cantidad no se usa
    public record Costo(@NotBlank String nombre, @NotNull BigDecimal valor, Integer cantidad, Integer dias,
                        @NotNull Pagan pagan) {
    }
}
