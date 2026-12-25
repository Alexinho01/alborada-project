package com.test.alboradaproject.domain.entities;

import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import java.math.BigDecimal;
import java.time.LocalDate;

// Un cobro extraordinario; sus deudas apuntan a él para corregirlas juntas
@Entity
@Table(name = "cobros")
@Data
public class Cobro {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, columnDefinition = "text")
    private String motivo;

    @Column(precision = 10, scale = 2, nullable = false)
    private BigDecimal monto;

    @Column(nullable = false)
    private LocalDate vence;

    // Solo un beneficio: lo que vale cada venta y cuántas son obligatorias. El monto es el producto
    @Column(precision = 10, scale = 2)
    private BigDecimal valorVenta;

    private Integer obligatorias;

    // Solo un campamento: el monto es el precio del beneficiario y estos son el del apoderado
    // y cuántos dirigentes van
    @Column(precision = 10, scale = 2)
    private BigDecimal montoApoderado;

    private Integer dirigentes;

    // Un campamento puede tomar sus fechas de un evento del calendario
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "evento_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Evento evento;

    // Sin unidad, el cobro es para todo el grupo
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "unidad_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Unidad unidad;
}
