package com.test.alboradaproject.dto;

import com.test.alboradaproject.domain.entities.Patrulla.Color;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record ListaResponse(List<Cobro> cobros, List<Persona> beneficiarios, List<Inactivo> inactivos) {

    public record Inactivo(Long id, String nombre, String unidad, CambiosResponse.Situacion situacion,
                           LocalDate desde) {
    }

    public record Cobro(Long id, String motivo, BigDecimal monto) {
    }

    public record Patrulla(Long id, String nombre, Color color) {
    }

    public record Contacto(String nombre, String telefono) {
    }

    // pagado va vacío si no se le cobró
    public record Pago(Long cobroId, Boolean pagado) {
    }

    public record Persona(Long id, String nombre, String unidad, String rut, LocalDate fechaNacimiento, Integer edad,
                          String direccion, Patrulla patrulla, String etapa, String etapaCorresponde,
                          boolean credencialPagada, boolean fichaMedica, boolean autorizaImagen, Contacto contacto,
                          BigDecimal atrasado, List<Pago> pagos, boolean faltanDatos) {
    }
}
