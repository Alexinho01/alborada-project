package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Cambio.Estado;
import com.test.alboradaproject.domain.entities.Cambio.Tipo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record CambiosResponse(Situacion situacion, LocalDate desde, String siguiente, Pedido pedido, Rechazo rechazo,
                              Efectos efectos, List<Hecho> historial) {

    public enum Situacion {
        PARTICIPA, RECESO, RETIRO, INACTIVO
    }

    // desde va solo en un receso o un retiro
    public record Estancia(Situacion situacion, LocalDate desde) {
    }

    public record Pedido(Long id, Tipo tipo, LocalDate desde, Estado estado, String unidadNueva,
                         boolean puedeCancelar) {
    }

    public record Rechazo(Tipo tipo, String respuesta) {
    }

    // Lo que pasaría con un receso o un retiro
    public record Efectos(List<String> meses, BigDecimal monto, BigDecimal credencial, List<String> campamentos,
                          boolean conSaldo) {
    }

    public record Hecho(Tipo tipo, LocalDate desde, String unidad, String unidadNueva) {
    }
}
