package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Gasto.Estado;

import java.time.LocalDate;

public record CompraFila(Long id, LocalDate fecha, String que, String paraQue, Long monto, Estado estado,
                         String motivo, String subidaPor) {
}
