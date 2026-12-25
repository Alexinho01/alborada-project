package com.test.alboradaproject.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CampamentoResumen(Long id, String nombre, LocalDate vence, BigDecimal precio,
                                BigDecimal precioApoderado, long beneficiarios, long apoderados, int dirigentes,
                                long juntado, long gastado, boolean anulado, LocalDate desde, LocalDate hasta) {
}
