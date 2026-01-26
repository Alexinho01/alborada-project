package com.test.alboradaproject.domain.entities;

import jakarta.persistence.*;
import lombok.Data;

@Entity
@Table(name = "usuarios")
@Data
public class Usuario {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nombre;

    @Column(unique = true, nullable = false)
    private String email;

    @Column(unique = true, nullable = false)
    private Integer rol;

    @Column(length = 20)
    private String telefono;

    @ManyToOne
    @JoinColumn(name = "unidad_id")
    private Unidad unidad;
}