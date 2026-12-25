package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Asistencia.Marca;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record AsistenciaRequest(@NotNull Boolean huboActividad, List<@Valid @NotNull Fila> marcas) {

    public record Fila(@NotNull Long beneficiarioId, @NotNull Marca marca) {
    }
}
