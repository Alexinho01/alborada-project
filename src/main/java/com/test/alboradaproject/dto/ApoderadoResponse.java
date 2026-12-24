package com.test.alboradaproject.dto;

// enlace y whatsapp vienen solo cuando la cuenta se acaba de crear
public record ApoderadoResponse(String nombre, boolean cuentaNueva, String enlace, String whatsapp) {
}
