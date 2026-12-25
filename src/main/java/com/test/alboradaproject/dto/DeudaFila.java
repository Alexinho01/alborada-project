package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Deuda.TipoDeuda;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

// Una deuda con la persona que la debe, leída en una sola consulta
public record DeudaFila(Long pagoId, Long beneficiarioId, String beneficiario, String unidad,
                        Long usuarioId, String usuario,
                        Long id, TipoDeuda tipo, String motivo, String mes, BigDecimal monto, String estado,
                        LocalDate vence, LocalDateTime fechaPago, BigDecimal abonado,
                        Long campamentoId) {
    public BigDecimal falta() {
        return monto.subtract(abonado);
    }

    public String persona() {
        return beneficiarioId != null ? beneficiario : usuario;
    }
}
