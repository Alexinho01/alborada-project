package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Gasto.Estado;
import com.test.alboradaproject.domain.entities.Gasto.SaleDe;

import java.time.LocalDate;

public record GastoFila(Long id, LocalDate fecha, String que, String paraQue, Long monto, SaleDe saleDe,
                        Estado estado, String motivo, String anotadoPor) {
}
