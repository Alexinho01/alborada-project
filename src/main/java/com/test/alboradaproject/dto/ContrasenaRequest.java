package com.test.alboradaproject.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ContrasenaRequest(@NotBlank String codigo, @NotNull String contrasena) {
}
