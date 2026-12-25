package com.test.alboradaproject.dto;

import jakarta.validation.constraints.NotNull;

public record RevisionRequest(@NotNull Boolean aceptar, String motivo) {
}
