package com.test.alboradaproject.dto;

import jakarta.validation.constraints.NotNull;

public record CredencialRequest(@NotNull Long usuarioId) {
}
