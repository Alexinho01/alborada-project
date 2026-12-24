package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Unidad;

public record UnidadResponse(Long id, String nombre) {
    public static UnidadResponse de(Unidad unidad) {
        return new UnidadResponse(unidad.getId(), unidad.getNombre());
    }
}
