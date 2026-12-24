package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Deuda;
import com.test.alboradaproject.domain.entities.Valor;

import java.math.BigDecimal;
import java.time.YearMonth;

// Las confirmaciones van como sí o no, sin nombres
public record ValorResponse(Long id, Deuda.TipoDeuda tipo, BigDecimal monto, String mes, boolean pendiente,
                            boolean confirmadoTesorero, boolean confirmadoResponsable) {

    public static ValorResponse de(Valor v) {
        return new ValorResponse(v.getId(), v.getTipo(), v.getMonto(), YearMonth.from(v.getDesde()).toString(),
                v.pendiente(), v.getConfirmadoTesorero() != null, v.getConfirmadoResponsable() != null);
    }
}
