package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Deuda.TipoDeuda;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

// Una deuda con la persona que la debe, leída en una sola consulta
public record DeudaFila(Long pagoId, Long beneficiarioId, String beneficiario, String unidadBeneficiario,
                        Long usuarioId, String usuario, String unidadUsuario,
                        Long id, TipoDeuda tipo, String motivo, String mes, BigDecimal monto, String estado,
                        LocalDate vence, LocalDateTime fechaPago) {
    public Long personaId() {
        return beneficiarioId != null ? beneficiarioId : usuarioId;
    }

    public String persona() {
        return beneficiarioId != null ? beneficiario : usuario;
    }

    public String unidad() {
        return beneficiarioId != null ? unidadBeneficiario : unidadUsuario;
    }
}
