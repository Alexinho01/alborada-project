package com.test.alboradaproject.dto;

import java.time.LocalDateTime;

public record RegistroResponse(LocalDateTime fecha, String nombre, String correo,
                               String rol, String accion, String detalle) {
}
