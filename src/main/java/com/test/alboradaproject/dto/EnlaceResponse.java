package com.test.alboradaproject.dto;

// correo va vacío si no se intentó: cuenta sin correo o sin servidor
public record EnlaceResponse(String enlace, String whatsapp, EstadoCorreo correo) {

    public EnlaceResponse(String enlace, String whatsapp) {
        this(enlace, whatsapp, null);
    }

    public EnlaceResponse conCorreo(EstadoCorreo estado) {
        return new EnlaceResponse(enlace, whatsapp, estado);
    }
}
