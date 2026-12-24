package com.test.alboradaproject.domain.entities;

import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import org.hibernate.annotations.ColumnDefault;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "beneficiarios")
@Data
public class Beneficiario {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nombre;

    @Column(nullable = false, unique = true)
    private String rut;

    private LocalDate fechaNacimiento;
    private String direccion;

    @ManyToOne
    @JoinColumn(name = "unidad_id", nullable = false)
    private Unidad unidad;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToMany
    @JoinTable(
            name = "beneficiarios_apoderados",
            joinColumns = @JoinColumn(name = "beneficiario_id"),
            inverseJoinColumns = @JoinColumn(name = "apoderado_id")
    )
    private Set<Usuario> apoderados = new HashSet<>();

    @Column(nullable = false)
    @ColumnDefault("true")
    private boolean activo = true;
}
