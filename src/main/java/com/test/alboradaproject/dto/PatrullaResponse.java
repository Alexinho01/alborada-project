package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Patrulla.Color;

public record PatrullaResponse(Long id, String nombre, Color color, Long unidadId, String unidad, long total) {
}
