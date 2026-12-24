package com.test.alboradaproject.dto;

import jakarta.validation.constraints.Email;

public record ApoderadoRequest(String nombre, @Email String correo, String telefono) {
}
