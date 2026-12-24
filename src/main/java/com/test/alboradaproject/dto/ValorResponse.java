package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Deuda;
import com.test.alboradaproject.domain.entities.Valor;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ValorResponse(Long id, Deuda.TipoDeuda tipo, BigDecimal monto, LocalDate desde) {

    public static ValorResponse de(Valor v) {
        return new ValorResponse(v.getId(), v.getTipo(), v.getMonto(), v.getDesde());
    }
}
