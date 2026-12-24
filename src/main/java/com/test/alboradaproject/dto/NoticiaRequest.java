package com.test.alboradaproject.dto;

// Al corregir solo se usan el título y el texto
public record NoticiaRequest(String titulo, String texto, Long unidadId) {
}
