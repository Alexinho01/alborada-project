package com.test.alboradaproject.dto;

import java.util.List;

public record DineroResponse(CajaResponse grupo, CajaResponse formacion, List<Unidad> unidades) {

    public record Unidad(Long unidadId, String unidad, long recaudado, long gastado, long queda,
                         long aporte) {
    }
}
