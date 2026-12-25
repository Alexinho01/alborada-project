package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Solicitud.Estado;

import java.time.LocalDate;

// tiene, comprado y falta solo van en las que el tesorero tiene por revisar
public record SolicitudResponse(Long id, Long unidadId, String unidad, LocalDate fecha, Long monto, String motivo,
                                Estado estado, Long aporte, String respuesta, String pedidaPor, Long tiene, Long comprado, Long falta) {

    public SolicitudResponse(Long id, Long unidadId, String unidad, LocalDate fecha, Long monto, String motivo,
                             Estado estado, Long aporte, String respuesta, String pedidaPor) {
        this(id, unidadId, unidad, fecha, monto, motivo, estado, aporte, respuesta, pedidaPor, null, null, null);
    }
}
