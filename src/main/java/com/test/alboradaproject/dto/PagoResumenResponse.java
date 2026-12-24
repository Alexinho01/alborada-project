package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Pago.Medio;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

// La unidad es la del beneficiario; la de un usuario va vacía
public record PagoResumenResponse(Long id, LocalDateTime fecha, BigDecimal total, Medio medio,
                                  String registradoPor, Long beneficiarioId, Long usuarioId, String nombre,
                                  String unidad, List<DeudaResponse> deudas, BigDecimal saldoUsado) {
    public PagoResumenResponse(Long id, LocalDateTime fecha, BigDecimal total, Medio medio, String registradoPor) {
        this(id, fecha, total, medio, registradoPor, null, null, null, null, List.of(),
                BigDecimal.ZERO);
    }

    public PagoResumenResponse con(List<DeudaFila> filas, BigDecimal usado) {
        DeudaFila primera = filas.getFirst();
        return new PagoResumenResponse(id, fecha, total, medio, registradoPor, primera.beneficiarioId(),
                primera.usuarioId(), primera.persona(), primera.unidad(),
                filas.stream().map(DeudaResponse::de).toList(), usado);
    }
}
