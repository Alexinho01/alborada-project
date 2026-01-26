package com.test.alboradaproject.domain.entities;

import jakarta.persistence.*;
import lombok.Data;

@Entity
@Table(name = "deudas")
@Data
public class Deuda {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(precision = 10, scale = 2, nullable = false)
    private java.math.BigDecimal monto;

    @Column(nullable = false, length = 20)
    private String estado; // "PENDIENTE", "PAGADO"

    @Column(name = "mes_ref", length = 7) // Formato "2026-01"
    private String mesRef;

    @ManyToOne
    @JoinColumn(name = "beneficiario_id", nullable = false)
    private Beneficiario beneficiario;

    @ManyToOne
    @JoinColumn(name = "pago_id")
    private Pago pago;
}