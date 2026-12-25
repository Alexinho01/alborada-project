package com.test.alboradaproject.services;

import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.Map;

// Las etapas de cada unidad, en orden, con la edad en que empieza cada una
public final class Etapas {

    // Sin edad: en Pioneros y Caminantes se avanza por objetivos
    public record Etapa(String nombre, Integer desde) {
    }

    private static final Map<String, List<Etapa>> POR_UNIDAD = Map.of(
            "Golondrinas", List.of(new Etapa("Pichón", 7), new Etapa("Aprendiz", 8),
                    new Etapa("Viajera", 9), new Etapa("Guía de Vuelo", 10)),
            "Lobatos", List.of(new Etapa("Lobezno", 7), new Etapa("Saltador", 8),
                    new Etapa("Diestro", 9), new Etapa("Cazador", 10)),
            "Guías", List.of(new Etapa("Alba", 11), new Etapa("Amanecer", 12),
                    new Etapa("Luz", 13), new Etapa("Resplandor", 14)),
            "Scouts", List.of(new Etapa("Cernícalo", 11), new Etapa("Halcón", 12),
                    new Etapa("Águila", 13), new Etapa("Cóndor", 14)),
            "Pioneros", List.of(new Etapa("Sendero", null), new Etapa("Cumbre", null)),
            "Caminantes", List.of(new Etapa("Fuego", null), new Etapa("Antorcha", null)));

    private Etapas() {
    }

    public static boolean esDe(String unidad, String etapa) {
        return POR_UNIDAD.getOrDefault(unidad, List.of()).stream().anyMatch(e -> e.nombre().equals(etapa));
    }

    // La última que ya empezó; antes de la primera edad, la primera
    public static String corresponde(String unidad, LocalDate nacimiento, LocalDate hoy) {
        List<Etapa> etapas = POR_UNIDAD.getOrDefault(unidad, List.of());
        if (nacimiento == null || etapas.isEmpty() || etapas.getFirst().desde() == null) {
            return null;
        }
        int edad = Period.between(nacimiento, hoy).getYears();
        return etapas.stream().filter(e -> edad >= e.desde()).reduce((antes, despues) -> despues)
                .orElse(etapas.getFirst()).nombre();
    }
}
