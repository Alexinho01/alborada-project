package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Pago.Medio;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record VentasResponse(BeneficioResponse beneficio, List<Persona> personas) {

    public record Persona(Long beneficiarioId, String nombre, String unidad, boolean pagado, Integer vendidas,
                          BigDecimal alSaldo, Medio medio, LocalDateTime fecha) {
    }
}
