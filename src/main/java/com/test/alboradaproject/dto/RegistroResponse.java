package com.test.alboradaproject.dto;

import java.time.LocalDateTime;

public record RegistroResponse(LocalDateTime fecha, String nombre, String correo, String rol, String accion,
                               String detalle, TipoRegistro tipo) {

    public RegistroResponse(LocalDateTime fecha, String nombre, String correo, String rol, String accion,
                            String detalle) {
        this(fecha, nombre, correo, rol, accion, detalle, TipoRegistro.de(accion));
    }

    public RegistroResponse conDetalle(String texto) {
        return new RegistroResponse(fecha, nombre, correo, rol, accion, texto, tipo);
    }
}
