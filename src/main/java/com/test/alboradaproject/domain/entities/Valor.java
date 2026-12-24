package com.test.alboradaproject.domain.entities;

import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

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

    // Día 1 del mes desde el que rige; en una corrección de la credencial, el día en que se propuso
    @Column(nullable = false)
    private LocalDate desde;

    // Solo en una corrección de la credencial: rige cuando están las dos confirmaciones
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "propuesto_por")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Usuario propuestoPor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "confirmado_tesorero")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Usuario confirmadoTesorero;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "confirmado_responsable")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Usuario confirmadoResponsable;

    public boolean pendiente() {
        return propuestoPor != null && (confirmadoTesorero == null || confirmadoResponsable == null);
    }
}
