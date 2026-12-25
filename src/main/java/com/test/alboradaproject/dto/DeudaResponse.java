package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Deuda;
import com.test.alboradaproject.domain.entities.Deuda.TipoDeuda;

import java.math.BigDecimal;

public record DeudaResponse(Long id, TipoDeuda tipo, String motivo, String mes, BigDecimal monto,
                            BigDecimal abonado) {
    public static DeudaResponse de(Deuda deuda) {
        return new DeudaResponse(deuda.getId(), deuda.getTipo(), motivo(deuda.getTipo(), deuda.getMotivo()),
                deuda.getMesRef(), deuda.getMonto(), deuda.getAbonado());
    }

    public static DeudaResponse de(DeudaFila fila) {
        return new DeudaResponse(fila.id(), fila.tipo(), motivo(fila.tipo(), fila.motivo()), fila.mes(), fila.monto(),
                fila.abonado());
    }

    // Solo los cobros extraordinarios guardan un motivo
    static String motivo(TipoDeuda tipo, String guardado) {
        return switch (tipo) {
            case CUOTA_MENSUAL -> "Cuota mensual";
            case REGISTRO -> "Credencial";
            case BENEFICIOS -> guardado;
        };
    }
}
