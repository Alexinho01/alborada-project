package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Deuda.TipoDeuda;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record DeudaDetalleResponse(Long id, TipoDeuda tipo, String motivo, String mes, BigDecimal monto,
                                   String estado, LocalDate vence, boolean atrasada, LocalDateTime fechaPago) {
    public static DeudaDetalleResponse de(DeudaFila fila, LocalDate hoy) {
        return new DeudaDetalleResponse(fila.id(), fila.tipo(), DeudaResponse.motivo(fila.tipo(), fila.motivo()),
                fila.mes(), fila.monto(), fila.estado(), fila.vence(),
                fila.estado().equals("PENDIENTE") && fila.vence().isBefore(hoy), fila.fechaPago());
    }
}
