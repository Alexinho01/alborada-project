package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Gasto.SaleDe;

import java.math.BigDecimal;
import java.time.LocalDate;

public record GastoRequest(String que, String paraQue, BigDecimal monto, LocalDate fecha, SaleDe saleDe,
                           Long cobroId, Long costoId) {
}
