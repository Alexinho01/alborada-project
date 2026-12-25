package com.test.alboradaproject.dto;

import jakarta.validation.constraints.NotNull;

public record ProgresionRequest(Long patrullaId, String etapa, @NotNull Boolean fichaMedica,
                                @NotNull Boolean autorizaImagen) {
}
