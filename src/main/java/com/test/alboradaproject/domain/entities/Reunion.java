package com.test.alboradaproject.domain.entities;

import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import java.time.LocalDate;

// Un día de una unidad, con o sin actividad
@Entity
@Table(name = "reuniones", uniqueConstraints = @UniqueConstraint(
        name = "reuniones_unidad_fecha", columnNames = {"unidad_id", "fecha"}))
@Data
public class Reunion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "unidad_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Unidad unidad;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(nullable = false)
    private boolean huboActividad;
}
