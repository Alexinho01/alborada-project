package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Beneficiario;

public record BeneficiarioResponse(Long id, String nombre, String unidad) {

    public static BeneficiarioResponse de(Beneficiario b) {
        return new BeneficiarioResponse(b.getId(), b.getNombre(), b.getUnidad().getNombre());
    }
}
