package com.test.alboradaproject.domain.entities;

import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

@Entity
@Table(name = "patrullas")
@Data
public class Patrulla {

    // Claves fijas, no un color libre
    public enum Color {
        VERDE, AMARILLO, ROJO, AZUL, NARANJO, MORADO
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, columnDefinition = "text")
    private String nombre;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Color color;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "unidad_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Unidad unidad;
}
