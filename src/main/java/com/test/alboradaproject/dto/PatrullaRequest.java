package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Patrulla.Color;
import jakarta.validation.constraints.NotNull;

// Al corregir solo se usan el nombre y el color
public record PatrullaRequest(Long unidadId, String nombre, @NotNull Color color) {
}
