package com.test.alboradaproject.domain.entities;

import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "pagos")
@Data
public class Pago {

    public enum Medio {
        EFECTIVO, TRANSFERENCIA, SALDO
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDateTime fecha;

    @Column(precision = 10, scale = 2, nullable = false)
    private BigDecimal monto;

    @Column(name = "transaccion_id")
    private String transaccionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Medio medio;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "registrado_por", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Usuario registradoPor;

    // Un pago anulado no se borra: queda con quién lo anuló, cuándo y por qué
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "anulado_por")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Usuario anuladoPor;

    @Column(name = "anulado_fecha")
    private LocalDateTime anuladoFecha;

    @Column(name = "anulado_motivo", columnDefinition = "text")
    private String anuladoMotivo;
}
