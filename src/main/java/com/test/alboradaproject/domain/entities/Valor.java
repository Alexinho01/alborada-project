package com.test.alboradaproject.domain.entities;

import jakarta.persistence.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "valores",
        uniqueConstraints = @UniqueConstraint(name = "valores_tipo_desde", columnNames = {"tipo", "desde"}))
@Data
public class Valor {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Deuda.TipoDeuda tipo;

    @Column(precision = 10, scale = 2, nullable = false)
    private BigDecimal monto;

    // Día 1 del mes desde el que rige; en la credencial cambiada a mano, el día del cambio
    @Column(nullable = false)
    private LocalDate desde;
}
