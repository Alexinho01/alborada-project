package com.test.alboradaproject.domain.entities;

import jakarta.persistence.*;
import lombok.Data;

@Entity
@Table(name = "beneficiarios")
@Data
public class Beneficiario {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nombre;

    @ManyToOne
    @JoinColumn(name = "unidad_id", nullable = false)
    private Unidad unidad;

    @ManyToOne
    @JoinColumn(name = "apoderado_id", nullable = false)
    private Usuario apoderado;
}
