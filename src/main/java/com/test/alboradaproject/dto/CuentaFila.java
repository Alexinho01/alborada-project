package com.test.alboradaproject.dto;

// Una fila por cada rol de la cuenta
public record CuentaFila(Long id, String nombre, boolean activo, String unidad, String rol) {
}
