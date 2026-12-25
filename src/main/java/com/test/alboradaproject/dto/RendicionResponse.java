package com.test.alboradaproject.dto;

import java.time.LocalDate;
import java.util.List;

// recaudado, gastado, queda y aporte van vacíos para el Asistente de Unidad
public record RendicionResponse(Long unidadId, String unidad, String mes, LocalDate plazo, boolean abierto,
                                TesoreroUnidadResponse tesorero, List<OpcionResponse> dirigentes,
                                List<CompraFila> compras, long total, long aceptado, int porRevisar,
                                TransferenciaResponse transferencia, Long recaudado, Long gastado, Long queda,
                                Long aporte) {
}
