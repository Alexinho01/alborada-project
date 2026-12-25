package com.test.alboradaproject.domain.entities;

import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.time.LocalDate;

// Una unidad pide más dinero antes de comprar
@Entity
@Table(name = "solicitudes")
@Data
public class Solicitud {

    public enum Estado {
        POR_REVISAR, ACEPTADA, RECHAZADA
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "unidad_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Unidad unidad;

    @Column(nullable = false)
    private Long monto;

    @Column(nullable = false, columnDefinition = "text")
    private String motivo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Estado estado;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Usuario usuario;

    @Column(nullable = false)
    private LocalDate fecha;

    // Lo que puso el grupo al aceptar
    private Long aporte;

    // Por qué se rechazó
    @Column(columnDefinition = "text")
    private String respuesta;
}
