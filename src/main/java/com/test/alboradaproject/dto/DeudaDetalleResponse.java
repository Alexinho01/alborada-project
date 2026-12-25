package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Deuda;
import com.test.alboradaproject.domain.entities.Deuda.TipoDeuda;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record DeudaDetalleResponse(Long id, TipoDeuda tipo, String motivo, String mes, BigDecimal monto,
                                   String estado, LocalDate vence, boolean atrasada, LocalDateTime fechaPago,
                                   BigDecimal abonado, Long campamentoId) {
    public static DeudaDetalleResponse de(DeudaFila fila, LocalDate hoy) {
        boolean vencida = Deuda.credencialVencida(fila.tipo(), fila.estado(), fila.vence(), hoy);
        return new DeudaDetalleResponse(fila.id(), fila.tipo(), DeudaResponse.motivo(fila.tipo(), fila.motivo()),
                fila.mes(), fila.monto(), vencida ? "VENCIDA" : fila.estado(), fila.vence(),
                !vencida && fila.estado().equals("PENDIENTE") && fila.vence().isBefore(hoy), fila.fechaPago(),
                fila.abonado(), fila.campamentoId());
    }
}
