package com.test.alboradaproject.dto;

// Lo que ha entrado, lo que se gastó y lo que queda, desde el principio
public record CajaResponse(long recaudado, long gastado, long queda) {

    public static CajaResponse de(long recaudado, long gastado) {
        return new CajaResponse(recaudado, gastado, recaudado - gastado);
    }
}
