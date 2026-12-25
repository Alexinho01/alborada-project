package com.test.alboradaproject.domain.entities;

import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import java.time.LocalDate;

// Una compra de una unidad o un gasto del grupo o de formación
@Entity
@Table(name = "gastos")
@Data
public class Gasto {

    // COBRO es un campamento, y lleva además el costo al que corresponde
    public enum SaleDe {
        UNIDAD, GRUPO, FORMACION, COBRO
    }

    public enum Estado {
        POR_REVISAR, ACEPTADO, RECHAZADO, ANULADO
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, columnDefinition = "text")
    private String que;

    @Column(columnDefinition = "text")
    private String paraQue;

    @Column(nullable = false)
    private Long monto;

    @Column(nullable = false)
    private LocalDate fecha;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SaleDe saleDe;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "unidad_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Unidad unidad;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cobro_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Cobro cobro;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "costo_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Costo costo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Estado estado;

    // Por qué se rechazó o se anuló
    @Column(columnDefinition = "text")
    private String motivo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transferencia_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Transferencia transferencia;
}
