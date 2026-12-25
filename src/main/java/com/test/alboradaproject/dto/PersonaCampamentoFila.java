package com.test.alboradaproject.dto;

import java.math.BigDecimal;

public record PersonaCampamentoFila(Long cobroId, Long deudaId, Long beneficiarioId, String beneficiario,
                                    String unidad, Long usuarioId, String usuario, BigDecimal monto,
                                    BigDecimal abonado, String estado) {
}
