package com.test.alboradaproject.dto;

// Lo que ha entrado, lo que se gastó y lo que queda, desde el principio.
// aportes es la parte de gastado que se puso a las unidades, sin boleta
public record CajaResponse(long recaudado, long gastado, long queda, long aportes) {

    public static CajaResponse de(long recaudado, long gastado, long aportes) {
        return new CajaResponse(recaudado, gastado + aportes, recaudado - gastado - aportes, aportes);
    }
}
