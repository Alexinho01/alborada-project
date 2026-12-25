package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Costo.Pagan;
import com.test.alboradaproject.domain.entities.Pago.Medio;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

// Lo que ven las familias: sin nombres, sin pagos de otros y sin gastos reales
public record DesgloseResponse(String nombre, LocalDate vence, BigDecimal precio, BigDecimal precioApoderado,
                               List<Costo> costos, List<Propio> mios, LocalDate desde, LocalDate hasta) {

    public record Costo(String nombre, long valor, int cantidad, Integer dias, long total, long entre) {
    }

    public record Propio(Long beneficiarioId, Long usuarioId, BigDecimal precio, BigDecimal abonado,
                         BigDecimal falta, List<Abono> abonos) {
    }

    public record Abono(Long deudaId, LocalDateTime fecha, BigDecimal monto, Medio medio) {
    }
}
