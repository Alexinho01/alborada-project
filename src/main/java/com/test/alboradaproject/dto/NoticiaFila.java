package com.test.alboradaproject.dto;

import java.time.LocalDateTime;

public record NoticiaFila(Long id, String titulo, String texto, Long unidadId, String unidad,
                          Long autorId, String autor, LocalDateTime fecha) {
}
