package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Pago.Medio;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;

// El total lo calcula el servidor; el medio falta solo si el saldo cubre todo
public record PagoRequest(Long beneficiarioId, Long usuarioId, List<@NotNull Long> deudaIds,
                          String adelantarHasta, Medio medio, Long saldoDe, BigDecimal saldoUsado) {
    public PagoRequest(Long beneficiarioId, Long usuarioId, List<Long> deudaIds, String adelantarHasta, Medio medio) {
        this(beneficiarioId, usuarioId, deudaIds, adelantarHasta, medio, null, null);
    }
}
