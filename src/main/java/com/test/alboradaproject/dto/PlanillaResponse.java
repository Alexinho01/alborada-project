package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Deuda.TipoDeuda;
import com.test.alboradaproject.domain.entities.Pago.Medio;

import java.math.BigDecimal;
import java.util.List;

public record PlanillaResponse(int anio, List<Integer> anios, String temporada, List<Columna> cobros,
                               List<Persona> personas, List<Reparto> reparto, DineroResponse dinero) {

    public enum TipoPersona {
        BENEFICIARIO, DIRIGENTE, APODERADO
    }

    // Un cobro extraordinario; sin unidad es para todo el grupo
    public record Columna(Long id, String motivo, String unidad, boolean beneficio) {
    }

    public record Persona(Long beneficiarioId, Long usuarioId, String nombre, String unidad, TipoPersona tipo,
                          boolean activo, BigDecimal atrasado, BigDecimal saldo,
                          List<Celda> deudas) {
    }

    public record Celda(Long id, TipoDeuda tipo, String mes, Long cobroId, BigDecimal monto, String estado,
                        boolean atrasada, Medio medio, BigDecimal abonado) {
    }

    public record Reparto(String unidad, BigDecimal total, BigDecimal grupo, BigDecimal formacion,
                          BigDecimal parteUnidad) {
    }
}
