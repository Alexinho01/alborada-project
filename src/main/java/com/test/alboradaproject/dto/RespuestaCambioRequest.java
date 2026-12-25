package com.test.alboradaproject.dto;

import jakarta.validation.constraints.NotNull;

public record RespuestaCambioRequest(@NotNull Boolean aceptar, String respuesta) {
}
