package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Deuda.TipoDeuda;
import com.test.alboradaproject.domain.entities.Pago.Medio;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PlanillaFila(Long beneficiarioId, Long usuarioId, Long id, TipoDeuda tipo, String mes, Long cobroId,
                           BigDecimal monto, String estado, LocalDate vence, Medio medio,
                           BigDecimal abonado) {
}
