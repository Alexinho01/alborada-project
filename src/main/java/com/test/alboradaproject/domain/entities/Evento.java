package com.test.alboradaproject.domain.entities;

import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import java.time.LocalDate;

@Entity
@Table(name = "eventos")
@Data
public class Evento {

    public enum Tipo {
        UNIDAD, GRUPO, DISTRITO
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, columnDefinition = "text")
    private String nombre;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Tipo tipo;

    private LocalDate fecha;

    private LocalDate fechaFin;

    @Column(columnDefinition = "text")
    private String encargado;

    private Integer valor;

    // Sin unidad, el evento es de todo el grupo
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "unidad_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Unidad unidad;
}
