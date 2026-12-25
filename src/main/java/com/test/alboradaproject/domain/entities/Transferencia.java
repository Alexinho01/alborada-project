package com.test.alboradaproject.domain.entities;

import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import java.time.LocalDate;

// La devolución a una unidad: una por mes
@Entity
@Table(name = "transferencias", uniqueConstraints = @UniqueConstraint(
        name = "transferencias_unidad_mes", columnNames = {"unidad_id", "mes"}))
@Data
public class Transferencia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "unidad_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Unidad unidad;

    // aaaa-mm
    @Column(nullable = false, length = 7)
    private String mes;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(nullable = false)
    private Long monto;

    // Vacío solo si el mes se cerró sin nada que transferir y sin tesorero de unidad
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recibe_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Usuario recibe;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "registrada_por", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Usuario registradaPor;
}
