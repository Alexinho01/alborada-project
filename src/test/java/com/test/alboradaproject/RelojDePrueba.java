package com.test.alboradaproject;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

// Reloj que la prueba deja en el día que quiera; sin fijar, marca la hora real
@TestConfiguration
public class RelojDePrueba {

    public static class Reloj extends Clock {
        private LocalDate dia;

        public void fijar(String fecha) {
            dia = LocalDate.parse(fecha);
        }

        public void soltar() {
            dia = null;
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("America/Santiago");
        }

        @Override
        public Clock withZone(ZoneId zona) {
            return this;
        }

        @Override
        public Instant instant() {
            return dia == null ? Instant.now() : dia.atTime(12, 0).atZone(getZone()).toInstant();
        }
    }

    @Bean
    @Primary
    public Reloj relojFijo() {
        return new Reloj();
    }
}
