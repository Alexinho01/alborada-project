package com.test.alboradaproject.dto;

import java.time.LocalDateTime;

// Del autor solo el nombre
public record NoticiaResponse(Long id, String titulo, String texto, String unidad, String autor,
                              LocalDateTime fecha, boolean puedeCorregir, boolean puedeQuitar) {
}
