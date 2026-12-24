package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Beneficiario;

public record BeneficiarioResponse(Long id, String nombre, String unidad, ApoderadoResponse apoderado) {

    public static BeneficiarioResponse de(Beneficiario b, ApoderadoResponse apoderado) {
        return new BeneficiarioResponse(b.getId(), b.getNombre(), b.getUnidad().getNombre(), apoderado);
    }
}
