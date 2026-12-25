package com.test.alboradaproject.domain.entities;

import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import java.time.LocalDate;

// Un receso, un retiro, una vuelta o un cambio de unidad
@Entity
@Table(name = "cambios")
@Data
public class Cambio {

    public enum Tipo {
        RECESO, RETIRO, VUELTA, UNIDAD
    }

    public enum Estado {
        PENDIENTE, ACEPTADO, RECHAZADO, CANCELADO
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "beneficiario_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Beneficiario beneficiario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Tipo tipo;

    // Desde qué fecha cuenta; en un cambio de unidad, el día en que se aceptó
    @Column(nullable = false)
    private LocalDate desde;

    // En la que estaba
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "unidad_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Unidad unidad;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "unidad_nueva_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Unidad unidadNueva;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Estado estado;

    // Por qué se rechazó
    @Column(columnDefinition = "text")
    private String respuesta;

    // Quién lo pidió
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Usuario usuario;
}
