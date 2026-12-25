package com.test.alboradaproject.dto;

import java.time.LocalDate;

public record TransferenciaResponse(LocalDate fecha, Long monto, String recibe) {
}
