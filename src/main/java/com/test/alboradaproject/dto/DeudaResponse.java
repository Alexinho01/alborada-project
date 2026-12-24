package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Deuda;
import com.test.alboradaproject.domain.entities.Deuda.TipoDeuda;

import java.math.BigDecimal;

public record DeudaResponse(Long id, TipoDeuda tipo, String mes, BigDecimal monto) {
    public static DeudaResponse de(Deuda deuda) {
        return new DeudaResponse(deuda.getId(), deuda.getTipo(), deuda.getMesRef(), deuda.getMonto());
    }
}
