package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Usuario;

// enlace y whatsapp vienen solo con una cuenta nueva; aviso, solo con una que ya existía
public record ApoderadoResponse(Long id, String nombre, boolean cuentaNueva, String enlace, String whatsapp,
                                String aviso, EstadoCorreo correo) {

    public static ApoderadoResponse de(Usuario apoderado, boolean nueva, EnlaceResponse enlace) {
        String aviso = nueva ? null
                : "Confirma con el apoderado que puede entrar. Si no puede, pide un enlace al administrador";
        return new ApoderadoResponse(apoderado.getId(), apoderado.getNombre(), nueva,
                enlace.enlace(), enlace.whatsapp(), aviso, enlace.correo());
    }

    public ApoderadoResponse conCorreo(EstadoCorreo estado) {
        return new ApoderadoResponse(id, nombre, cuentaNueva, enlace, whatsapp, aviso, estado);
    }
}
