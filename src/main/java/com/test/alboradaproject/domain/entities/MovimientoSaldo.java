package com.test.alboradaproject.domain.entities;

import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import java.math.BigDecimal;
import java.time.LocalDateTime;

// Una fila cada vez que el saldo de un beneficiario sube o baja; el saldo es la suma y nada se borra
@Entity
@Table(name = "movimientos_saldo")
@Data
public class MovimientoSaldo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "beneficiario_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Beneficiario beneficiario;

    @Column(nullable = false)
    private LocalDateTime fecha;

    // Positivo si entra, negativo si se usa
    @Column(precision = 10, scale = 2, nullable = false)
    private BigDecimal monto;

    @Column(nullable = false, columnDefinition = "text")
    private String motivo;

    // El beneficio de donde salió
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cobro_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Cobro cobro;

    // El pago que lo usó o que lo creó
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pago_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Pago pago;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "registrado_por", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Usuario registradoPor;
}
