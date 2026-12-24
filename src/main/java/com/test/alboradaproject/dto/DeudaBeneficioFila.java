package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Pago.Medio;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// Una deuda de un beneficio, con el pago si está pagada
public record DeudaBeneficioFila(Long cobroId, Long beneficiarioId, Long deudaId, BigDecimal monto, String estado,
                                 Medio medio, LocalDateTime fecha, Long pagoId) {
}
