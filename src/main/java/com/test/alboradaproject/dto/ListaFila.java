package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Patrulla.Color;

import java.time.LocalDate;

public record ListaFila(Long id, String nombre, String unidad, String rut, LocalDate fechaNacimiento,
                        String direccion, Long patrullaId, String patrulla, Color color, String etapa,
                        boolean fichaMedica, boolean autorizaImagen, String contactoNombre, String contactoTelefono,
                        long credencialesPagadas, String nacionalidad, String genero) {
}
