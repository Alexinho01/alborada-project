package com.test.alboradaproject.dto;

import jakarta.validation.Valid;

// El RUT, la fecha de nacimiento y la dirección los completa después la familia
public record InscripcionRequest(String nombre, Long unidadId, @Valid ApoderadoRequest apoderado) {
}
