package com.test.alboradaproject.dto;

import java.time.LocalDate;

public record PendienteResponse(Long unidadId, String unidad, String mes, LocalDate plazo, long compras, long total,
                                long porRevisar, LocalDate seTransfiereDesde) {
}
