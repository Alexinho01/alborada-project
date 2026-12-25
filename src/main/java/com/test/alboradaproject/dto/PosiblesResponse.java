package com.test.alboradaproject.dto;

import java.util.List;

public record PosiblesResponse(List<Unidad> unidades, List<OpcionResponse> apoderados) {

    public record Unidad(Long unidadId, String unidad, List<OpcionResponse> beneficiarios) {
    }
}
