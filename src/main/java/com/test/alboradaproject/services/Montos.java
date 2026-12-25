package com.test.alboradaproject.services;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;

// Las validaciones que comparten las compras y los gastos
final class Montos {

    private static final BigDecimal MAXIMO = BigDecimal.valueOf(99_999_999);

    private Montos() {
    }

    static long entero(BigDecimal monto) {
        if (monto == null || monto.signum() <= 0 || monto.stripTrailingZeros().scale() > 0
                || monto.compareTo(MAXIMO) > 0) {
            throw malo("El monto debe ser un número entero mayor que 0");
        }
        return monto.longValueExact();
    }

    static String texto(String valor, int maximo, String nombre) {
        String texto = valor == null ? "" : valor.strip();
        if (texto.isEmpty() || texto.length() > maximo) {
            throw malo("Escribe " + nombre + ", hasta " + maximo + " caracteres");
        }
        return texto;
    }

    static LocalDate hastaHoy(LocalDate fecha, LocalDate hoy) {
        if (fecha == null || fecha.isAfter(hoy)) {
            throw malo("Elige una fecha hasta hoy");
        }
        return fecha;
    }

    static ResponseStatusException malo(String mensaje) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, mensaje);
    }
}
