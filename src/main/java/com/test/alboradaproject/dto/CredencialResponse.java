package com.test.alboradaproject.dto;

import java.time.LocalDate;

public record CredencialResponse(Long deudaId, Long usuarioId, String nombre, String estado, LocalDate vence) {
}
