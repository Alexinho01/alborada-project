package com.test.alboradaproject.dto;

import java.math.BigDecimal;

public record SolicitudRequest(BigDecimal monto, String motivo) {
}
