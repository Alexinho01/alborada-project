package com.test.alboradaproject.domain.entities;

import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

// Aparte del gasto, para que las listas no carguen el archivo
@Entity
@Table(name = "boletas")
@Data
public class Boleta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "gasto_id", nullable = false, unique = true)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Gasto gasto;

    // El tipo detectado en el contenido
    @Column(nullable = false, columnDefinition = "text")
    private String tipo;

    @Column(nullable = false)
    @ToString.Exclude
    private byte[] archivo;
}
