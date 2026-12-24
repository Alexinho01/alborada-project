package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Pago.Medio;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

// En un pago anulado la persona y las deudas van vacías: el vínculo se pierde al anular
public record PagoResumenResponse(Long id, LocalDateTime fecha, BigDecimal total, Medio medio,
                                  String registradoPor, String anuladoPor, LocalDateTime anuladoFecha,
                                  String anuladoMotivo, Long beneficiarioId, Long usuarioId, String nombre,
                                  List<DeudaResponse> deudas) {
    public PagoResumenResponse(Long id, LocalDateTime fecha, BigDecimal total, Medio medio,
                               String registradoPor, String anuladoPor, LocalDateTime anuladoFecha,
                               String anuladoMotivo) {
        this(id, fecha, total, medio, registradoPor, anuladoPor, anuladoFecha, anuladoMotivo,
                null, null, null, List.of());
    }

    public PagoResumenResponse con(List<DeudaFila> filas) {
        DeudaFila primera = filas.getFirst();
        return new PagoResumenResponse(id, fecha, total, medio, registradoPor, anuladoPor, anuladoFecha,
                anuladoMotivo, primera.beneficiarioId(), primera.usuarioId(), primera.persona(),
                filas.stream().map(DeudaResponse::de).toList());
    }
}
