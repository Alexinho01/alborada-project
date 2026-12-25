package com.test.alboradaproject.dto;

import jakarta.validation.constraints.NotNull;

public record TesoreroUnidadRequest(@NotNull Long usuarioId) {
}
