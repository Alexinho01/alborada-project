package com.test.alboradaproject.dto;

import java.util.List;

public record GastosResponse(CajaResponse grupo, CajaResponse formacion, List<GastoFila> gastos) {
}
