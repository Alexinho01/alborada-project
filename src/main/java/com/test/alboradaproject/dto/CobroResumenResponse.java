package com.test.alboradaproject.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

// Sin unidad, el cobro fue para todo el grupo
public record CobroResumenResponse(Long id, String motivo, BigDecimal monto, LocalDate vence, String unidad,
                                   long deudas, long pagadas, boolean anulado, boolean beneficio,
                                   boolean campamento) {
    public CobroResumenResponse(Long id, String motivo, BigDecimal monto, LocalDate vence, String unidad,
                                Long deudas, Long pagadas, Long anuladas,
                                Boolean beneficio, Boolean campamento) {
        // Un beneficio sin obligatorias no tiene deudas y no por eso está anulado
        this(id, motivo, monto, vence, unidad, deudas.longValue(), pagadas.longValue(),
                deudas > 0 && anuladas.equals(deudas), beneficio,
                campamento);
    }
}
