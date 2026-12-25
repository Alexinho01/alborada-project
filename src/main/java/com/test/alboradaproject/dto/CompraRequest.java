package com.test.alboradaproject.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CompraRequest(String que, String paraQue, BigDecimal monto, LocalDate fecha) {
}
