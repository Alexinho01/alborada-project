package com.test.alboradaproject.domain.entities;

import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

@Entity
@Table(name = "asistencias", uniqueConstraints = @UniqueConstraint(
        name = "asistencias_reunion_beneficiario", columnNames = {"reunion_id", "beneficiario_id"}))
@Data
public class Asistencia {

    public enum Marca {
        VINO, FALTO, JUSTIFICO
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reunion_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Reunion reunion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "beneficiario_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Beneficiario beneficiario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Marca marca;
}
