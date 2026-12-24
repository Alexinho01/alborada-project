package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Deuda;
import com.test.alboradaproject.domain.entities.Valor;

import java.math.BigDecimal;
import java.time.YearMonth;

public record ValorResponse(Deuda.TipoDeuda tipo, BigDecimal monto, String mes) {

    public static ValorResponse de(Valor v) {
        return new ValorResponse(v.getTipo(), v.getMonto(), YearMonth.from(v.getDesde()).toString());
    }
}
