package com.test.alboradaproject.domain.entities;

import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

// Una línea del desglose de un campamento
@Entity
@Table(name = "costos")
@Data
public class Costo {

    public enum Pagan {
        BENEFICIARIOS, TODOS
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cobro_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Cobro cobro;

    @Column(nullable = false, columnDefinition = "text")
    private String nombre;

    @Column(nullable = false)
    private Long valor;

    @Column(nullable = false)
    private Integer cantidad;

    // Solo un costo por persona y día
    private Integer dias;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Pagan pagan;

    public long total() {
        return Math.multiplyExact(Math.multiplyExact(valor, (long) cantidad), dias == null ? 1L : dias);
    }
}
