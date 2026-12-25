package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Cambio.Tipo;

import java.math.BigDecimal;
import java.time.LocalDate;

// Sin id de beneficiario: la unidad nueva no lo recibe antes de aceptar
public record CambioPendiente(Long id, Tipo tipo, LocalDate desde, String nombre, Integer edad, String unidad,
                              String unidadNueva, String pidio, Integer cuotas, BigDecimal monto, BigDecimal saldo,
                              boolean puedeResponder, boolean puedeCancelar) {
}
