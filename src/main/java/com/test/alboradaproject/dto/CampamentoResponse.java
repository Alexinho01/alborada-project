package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Costo.Pagan;
import com.test.alboradaproject.domain.entities.Gasto.Estado;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record CampamentoResponse(Long id, String nombre, LocalDate vence, BigDecimal precio,
                                 BigDecimal precioApoderado, int dirigentes, boolean anulado, List<Costo> costos,
                                 List<Persona> personas, List<Gasto> gastos, long juntado, long gastado, long caja,
                                 LocalDate desde, LocalDate hasta, Long eventoId) {

    public record Costo(Long id, String nombre, long valor, int cantidad, Integer dias, Pagan pagan, long previsto,
                        long gastado) {
    }

    public record Persona(Long deudaId, Long beneficiarioId, Long usuarioId, String nombre, String unidad,
                          BigDecimal precio, BigDecimal abonado, BigDecimal falta) {
    }

    // La boleta se pide en /api/boletas con el id del gasto
    public record Gasto(Long id, Long costoId, LocalDate fecha, String que, String paraQue, Long monto,
                        Estado estado, String motivo, String anotadoPor) {
    }
}
